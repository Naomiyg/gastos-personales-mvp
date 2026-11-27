package com.example.gastos.notifications;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.gastos.data.AppDatabase;
import com.example.gastos.data.Budget;
import com.example.gastos.data.Expense;
import com.example.gastos.security.Crypto;

import java.util.Calendar;
import java.util.List;

public class BudgetNotificationWorker extends Worker {
    private static final String CHANNEL_ID = "weekly_budget";

    public BudgetNotificationWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            AppDatabase db = AppDatabase.getInstance(getApplicationContext());
            List<Budget> budgets = db.budgetDao().getAll();
            if (budgets.isEmpty()) {
                return Result.success();
            }

            Calendar weekAgo = Calendar.getInstance();
            weekAgo.add(Calendar.DAY_OF_YEAR, -7);
            long cutoff = weekAgo.getTimeInMillis();
            double spent = 0;
            for (Expense expense : db.expenseDao().getAll()) {
                if (expense.occurredAt >= cutoff) {
                    spent += Double.parseDouble(Crypto.decrypt(expense.amountCipher));
                }
            }
            double limit = Double.parseDouble(Crypto.decrypt(budgets.get(0).weeklyLimitCipher));
            if (limit > 0 && spent >= limit * 0.8) {
                showNotification(spent, limit);
            }
            return Result.success();
        } catch (Exception error) {
            Log.e("BudgetWorker", "No se pudo comprobar el presupuesto semanal.", error);
            return Result.retry();
        }
    }

    private void showNotification(double spent, double limit) {
        Context context = getApplicationContext();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID,
                    "Presupuesto semanal", NotificationManager.IMPORTANCE_DEFAULT));
        }
        NotificationCompat.Builder notification = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Presupuesto semanal")
                .setContentText(String.format("Has usado %.0f de %.0f (80%% o más).", spent, limit))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true);
        try {
            NotificationManagerCompat.from(context).notify(80, notification.build());
        } catch (SecurityException error) {
            Log.w("BudgetWorker", "Permiso de notificaciones denegado.", error);
        }
    }
}
