package com.example.gastos.sync;

import com.example.gastos.data.AppDatabase;
import com.example.gastos.data.Budget;
import com.example.gastos.data.Expense;
import com.example.gastos.security.Crypto;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import java.util.concurrent.Executor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ExpenseSync {
    private ExpenseSync() {}

    public interface Callback {
        void onComplete(Exception error);
    }

    public static void sync(String uid, AppDatabase db, Executor executor, Callback callback) {
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        com.google.firebase.firestore.CollectionReference expenses =
                firestore.collection("users").document(uid).collection("expenses");
        List<String> deletedIds = db.syncDeletionDao().getAllIds();
        List<Task<Void>> deletions = new ArrayList<>();
        for (String id : deletedIds) {
            deletions.add(expenses.document(id).delete());
        }
        Tasks.whenAll(deletions).addOnSuccessListener(executor, ignored -> {
            if (!deletedIds.isEmpty()) {
                db.syncDeletionDao().remove(deletedIds);
            }
            syncExpenses(uid, db, executor, callback, expenses, firestore);
        }).addOnFailureListener(executor, callback::onComplete);
    }

    private static void syncExpenses(String uid, AppDatabase db, Executor executor, Callback callback,
                                    com.google.firebase.firestore.CollectionReference expenses,
                                    FirebaseFirestore firestore) {
        expenses.get()
                .addOnSuccessListener(executor, snapshot -> {
                    try {
                        for (DocumentSnapshot document : snapshot.getDocuments()) {
                            long remoteUpdatedAt = value(document.getLong("updatedAt"));
                            Expense local = db.expenseDao().findBySyncId(document.getId());
                            if (local == null || remoteUpdatedAt > local.updatedAt) {
                                String amount = document.getString("amount");
                                String description = document.getString("description");
                                Long categoryId = document.getLong("categoryId");
                                if (amount == null || description == null || categoryId == null) {
                                    continue;
                                }
                                long occurredAt = value(document.getLong("occurredAt"));
                                Expense incoming = new Expense(categoryId, remoteUpdatedAt, occurredAt,
                                        Crypto.encrypt(amount), Crypto.encrypt(description), Crypto.encrypt(""));
                                incoming.syncId = document.getId();
                                if (local != null) {
                                    incoming.id = local.id;
                                }
                                db.expenseDao().upsert(incoming);
                            }
                        }

                        List<Task<Void>> writes = new ArrayList<>();
                        for (Expense expense : db.expenseDao().getAll()) {
                            Map<String, Object> values = new HashMap<>();
                            values.put("amount", Crypto.decrypt(expense.amountCipher));
                            values.put("description", Crypto.decrypt(expense.descriptionCipher));
                            values.put("categoryId", expense.categoryId);
                            values.put("updatedAt", expense.updatedAt);
                            values.put("occurredAt", expense.occurredAt);
                            writes.add(expenses.document(expense.syncId).set(values, SetOptions.merge()));
                        }
                        Tasks.whenAll(writes).addOnSuccessListener(executor, ignored ->
                                        syncBudgets(uid, db, executor, callback, firestore))
                                .addOnFailureListener(executor, callback::onComplete);
                    } catch (Exception error) {
                        callback.onComplete(error);
                    }
                })
                .addOnFailureListener(executor, callback::onComplete);
    }

    private static long value(Long number) {
        return number == null ? 0 : number;
    }

    private static void syncBudgets(String uid, AppDatabase db, Executor executor, Callback callback,
                                    FirebaseFirestore firestore) {
        com.google.firebase.firestore.CollectionReference budgets =
                firestore.collection("users").document(uid).collection("budgets");
        budgets.get().addOnSuccessListener(executor, snapshot -> {
            try {
                for (DocumentSnapshot document : snapshot.getDocuments()) {
                    long id = Long.parseLong(document.getId());
                    Long categoryId = document.getLong("categoryId");
                    String limit = document.getString("weeklyLimit");
                    if (categoryId == null || limit == null) continue;
                    long updatedAt = value(document.getLong("updatedAt"));
                    Budget local = db.budgetDao().findById(id);
                    if (local == null || updatedAt > local.updatedAt) {
                        db.budgetDao().save(new Budget(id, categoryId, updatedAt, Crypto.encrypt(limit)));
                    }
                }
                List<Task<Void>> writes = new ArrayList<>();
                for (Budget budget : db.budgetDao().getAll()) {
                    Map<String, Object> values = new HashMap<>();
                    values.put("categoryId", budget.categoryId);
                    values.put("weeklyLimit", Crypto.decrypt(budget.weeklyLimitCipher));
                    values.put("updatedAt", budget.updatedAt);
                    writes.add(budgets.document(Long.toString(budget.id)).set(values, SetOptions.merge()));
                }
                Tasks.whenAll(writes).addOnSuccessListener(executor, ignored -> callback.onComplete(null))
                        .addOnFailureListener(executor, callback::onComplete);
            } catch (Exception error) {
                callback.onComplete(error);
            }
        }).addOnFailureListener(executor, callback::onComplete);
    }
}
