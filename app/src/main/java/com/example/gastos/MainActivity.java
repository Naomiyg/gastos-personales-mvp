package com.example.gastos;

import android.Manifest;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.example.gastos.data.AppDatabase;
import com.example.gastos.data.Budget;
import com.example.gastos.data.Category;
import com.example.gastos.data.Expense;
import com.example.gastos.data.ExpenseWithCategory;
import com.example.gastos.notifications.BudgetNotificationWorker;
import com.example.gastos.security.Crypto;
import com.example.gastos.sync.ExpenseSync;
import com.example.gastos.validation.ExpenseInputValidator;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.io.File;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity {
    private static final long DEFAULT_CATEGORY_ID = 1;
    private static final long DEFAULT_BUDGET_ID = 1;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private AppDatabase database;
    private FirebaseAuth auth;
    private LinearLayout root;
    private LinearLayout listContainer;
    private TextView statusText;
    private ProgressBar progress;
    private ActivityResultLauncher<Uri> cameraLauncher;
    private ActivityResultLauncher<String> notificationPermissionLauncher;
    private File pendingReceipt;
    private String firebaseInitError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        database = AppDatabase.getInstance(this);
        configureFirebase();
        cameraLauncher = registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
            if (success && pendingReceipt != null) {
                executor.execute(() -> {
                    try {
                        pendingReceipt = Crypto.encryptReceipt(pendingReceipt);
                        runOnUiThread(() -> showExpenseDialog(null));
                    } catch (Exception error) {
                        runOnUiThread(() -> {
                            if (pendingReceipt != null) pendingReceipt.delete();
                            pendingReceipt = null;
                            showError("No se pudo cifrar el ticket capturado.");
                        });
                    }
                });
            } else if (!success) {
                pendingReceipt = null;
                toast("No se capturó el ticket.");
            }
        });
        notificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> scheduleNotifications());
        showScreen();
    }

    @Override
    protected void onDestroy() {
        executor.shutdown();
        super.onDestroy();
    }

    private void configureFirebase() {
        if (BuildConfig.FIREBASE_API_KEY.isEmpty() || BuildConfig.FIREBASE_APP_ID.isEmpty()
                || BuildConfig.FIREBASE_PROJECT_ID.isEmpty()) {
            return;
        }
        try {
            FirebaseOptions options = new FirebaseOptions.Builder()
                    .setApiKey(BuildConfig.FIREBASE_API_KEY)
                    .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                    .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                    .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                    .build();
            FirebaseApp.initializeApp(this, options);
            auth = FirebaseAuth.getInstance();
        } catch (Exception error) {
            firebaseInitError = "No se pudo iniciar Firebase: " + error.getMessage();
        }
    }

    private void showScreen() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(16));
        root.setBackgroundColor(Color.rgb(245, 247, 245));
        setContentView(root);

        TextView title = new TextView(this);
        title.setText("Mis gastos");
        title.setTextSize(28);
        title.setTextColor(Color.rgb(25, 69, 60));
        title.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(title, matchWrap());

        statusText = new TextView(this);
        statusText.setTextColor(Color.DKGRAY);
        root.addView(statusText, matchWrap());
        progress = new ProgressBar(this);
        progress.setVisibility(View.GONE);
        root.addView(progress, matchWrap());

        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        if (user == null) {
            showAuthenticationForm();
            return;
        }
        showExpenseScreen(user);
    }

    private void showAuthenticationForm() {
        if (auth == null) {
            statusText.setText(firebaseInitError == null
                    ? "Configura Firebase en local.properties para habilitar el acceso seguro."
                    : firebaseInitError);
            addLabel("Autenticación por correo y contraseña. Tus gastos permanecen cifrados en este dispositivo.");
            return;
        }
        EditText email = editText("Correo electrónico", InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText password = editText("Contraseña (mínimo 6 caracteres)", InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(email, matchWrap());
        root.addView(password, matchWrap());
        addButton("Iniciar sesión", view -> authenticate(email, password, false));
        addButton("Crear cuenta", view -> authenticate(email, password, true));
    }

    private void authenticate(EditText emailField, EditText passwordField, boolean create) {
        String email = emailField.getText().toString().trim();
        String password = passwordField.getText().toString();
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() || password.length() < 6) {
            showError("Escribe un correo válido y una contraseña de al menos 6 caracteres.");
            return;
        }
        setLoading(true, create ? "Creando cuenta..." : "Iniciando sesión...");
        com.google.android.gms.tasks.Task<com.google.firebase.auth.AuthResult> task = create
                ? auth.createUserWithEmailAndPassword(email, password)
                : auth.signInWithEmailAndPassword(email, password);
        task.addOnCompleteListener(this, result -> {
            setLoading(false, "");
            if (result.isSuccessful()) {
                showScreen();
                scheduleNotifications();
                loadExpenses();
            } else {
                showError(result.getException() == null ? "No se pudo autenticar."
                        : "Error de acceso: " + result.getException().getLocalizedMessage());
            }
        });
    }

    private void showExpenseScreen(FirebaseUser user) {
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.VERTICAL);
        root.addView(actions, matchWrap());
        addButton(actions, "Nuevo gasto", view -> showExpenseDialog(null));
        addButton(actions, "Foto ticket", view -> captureReceipt());
        addButton(actions, "Presupuesto", view -> showBudgetDialog());
        addButton(actions, "Sincronizar", view -> syncExpenses(user));
        addButton(actions, "Salir", view -> {
            auth.signOut();
            showScreen();
        });

        ScrollView scroll = new ScrollView(this);
        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        loadExpenses();

        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            scheduleNotifications();
        }
    }

    private void loadExpenses() {
        if (listContainer == null) return;
        setLoading(true, "Cargando gastos...");
        executor.execute(() -> {
            try {
                database.categoryDao().insertDefault(new Category(DEFAULT_CATEGORY_ID, "General"));
                List<ExpenseWithCategory> items = database.expenseDao().getAllWithCategory();
                runOnUiThread(() -> {
                    setLoading(false, items.isEmpty() ? "Aún no tienes gastos registrados." : "");
                    listContainer.removeAllViews();
                    double total = 0;
                    for (ExpenseWithCategory item : items) {
                        try {
                            total += Double.parseDouble(Crypto.decrypt(item.expense.amountCipher));
                            addExpenseRow(item);
                        } catch (Exception error) {
                            showError("No se pudo descifrar un gasto. Comprueba el estado de la clave local.");
                        }
                    }
                    TextView totalLabel = new TextView(this);
                    totalLabel.setText("Total registrado: " + currency(total));
                    totalLabel.setTextColor(Color.rgb(25, 69, 60));
                    totalLabel.setTextSize(17);
                    totalLabel.setPadding(0, dp(12), 0, dp(16));
                    listContainer.addView(totalLabel, matchWrap());
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    setLoading(false, "");
                    showError("No se pudieron leer los gastos: " + error.getLocalizedMessage());
                });
            }
        });
    }

    private void addExpenseRow(ExpenseWithCategory item) throws Exception {
        Expense expense = item.expense;
        String amount = Crypto.decrypt(expense.amountCipher);
        String description = Crypto.decrypt(expense.descriptionCipher);
        TextView row = new TextView(this);
        row.setText(description + "\n" + currency(Double.parseDouble(amount)) + "  ·  " +
                (item.category == null ? "General" : item.category.name));
        row.setTextSize(16);
        row.setTextColor(Color.rgb(35, 45, 40));
        row.setPadding(dp(14), dp(14), dp(14), dp(14));
        row.setBackgroundColor(Color.WHITE);
        row.setOnClickListener(view -> showExpenseDialog(expense));
        row.setOnLongClickListener(view -> {
            new AlertDialog.Builder(this).setTitle("Eliminar gasto")
                    .setMessage("¿Quieres eliminar “" + description + "”?")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Eliminar", (dialog, which) -> deleteExpense(expense))
                    .show();
            return true;
        });
        LinearLayout.LayoutParams params = matchWrap();
        params.setMargins(0, dp(6), 0, dp(6));
        listContainer.addView(row, params);
    }

    private void showExpenseDialog(Expense existing) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        form.setPadding(pad, dp(8), pad, 0);
        EditText amount = editText("Importe (MXN)", InputType.TYPE_CLASS_NUMBER |
                InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText description = editText("Descripción", InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        if (existing != null) {
            try {
                amount.setText(Crypto.decrypt(existing.amountCipher));
                description.setText(Crypto.decrypt(existing.descriptionCipher));
            } catch (Exception error) {
                showError("No se pudo abrir este gasto cifrado.");
                return;
            }
        }
        form.addView(amount, matchWrap());
        form.addView(description, matchWrap());
        new AlertDialog.Builder(this).setTitle(existing == null ? "Nuevo gasto" : "Editar gasto")
                .setView(form)
                .setNegativeButton("Cancelar", null)
                .setNeutralButton("Guardar", (dialog, which) ->
                        saveExpense(existing, amount.getText().toString(), description.getText().toString()))
                .show();
    }

    private void saveExpense(Expense existing, String amountText, String descriptionText) {
        double value;
        String description;
        try {
            value = ExpenseInputValidator.parseAmount(amountText);
            description = ExpenseInputValidator.validateDescription(descriptionText);
        } catch (IllegalArgumentException error) {
            showError(error.getMessage());
            return;
        }
        setLoading(true, "Guardando gasto...");
        executor.execute(() -> {
            try {
                String receipt = pendingReceipt == null
                        ? (existing == null ? "" : Crypto.decrypt(existing.receiptPathCipher))
                        : pendingReceipt.getAbsolutePath();
                long now = System.currentTimeMillis();
                Expense expense = new Expense(DEFAULT_CATEGORY_ID, now,
                        existing == null ? now : existing.occurredAt,
                        Crypto.encrypt(Double.toString(value)), Crypto.encrypt(description), Crypto.encrypt(receipt));
                if (existing == null) {
                    database.expenseDao().insert(expense);
                } else {
                    expense.id = existing.id;
                    expense.syncId = existing.syncId;
                    database.expenseDao().update(expense);
                }
                pendingReceipt = null;
                runOnUiThread(this::loadExpenses);
            } catch (Exception error) {
                runOnUiThread(() -> {
                    setLoading(false, "");
                    showError("No se pudo guardar de forma segura: " + error.getLocalizedMessage());
                });
            }
        });
    }

    private void deleteExpense(Expense expense) {
        executor.execute(() -> {
            String receiptPath = "";
            try {
                receiptPath = Crypto.decrypt(expense.receiptPathCipher);
            } catch (Exception error) {
                android.util.Log.w("Expenses", "No se pudo descifrar la ruta del ticket al eliminar.", error);
            }
            try {
                database.runInTransaction(() -> {
                    database.expenseDao().delete(expense);
                    database.syncDeletionDao().add(new com.example.gastos.data.SyncDeletion(expense.syncId));
                });
                if (!receiptPath.isEmpty() && !new File(receiptPath).delete()) {
                    runOnUiThread(() -> toast("Gasto eliminado; no se pudo borrar el archivo de ticket cifrado."));
                }
                runOnUiThread(this::loadExpenses);
            } catch (Exception error) {
                runOnUiThread(() -> showError("No se pudo eliminar: " + error.getLocalizedMessage()));
            }
        });
    }

    private void showBudgetDialog() {
        EditText limit = editText("Límite semanal (MXN)", InputType.TYPE_CLASS_NUMBER |
                InputType.TYPE_NUMBER_FLAG_DECIMAL);
        executor.execute(() -> {
            try {
                Budget budget = database.budgetDao().findById(DEFAULT_BUDGET_ID);
                if (budget != null) {
                    String value = Crypto.decrypt(budget.weeklyLimitCipher);
                    runOnUiThread(() -> limit.setText(value));
                }
            } catch (Exception error) {
                runOnUiThread(() -> showError("No se pudo leer el presupuesto."));
            }
        });
        new AlertDialog.Builder(this).setTitle("Presupuesto semanal").setView(limit)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", (dialog, which) -> {
                    try {
                        double value = Double.parseDouble(limit.getText().toString().trim());
                        if (!Double.isFinite(value) || value <= 0 || value > 100_000_000) {
                            showError("El presupuesto debe ser mayor que cero.");
                            return;
                        }
                        executor.execute(() -> {
                            try {
                                database.categoryDao().insertDefault(new Category(DEFAULT_CATEGORY_ID, "General"));
                                database.budgetDao().save(new Budget(DEFAULT_BUDGET_ID, DEFAULT_CATEGORY_ID,
                                        System.currentTimeMillis(), Crypto.encrypt(Double.toString(value))));
                                runOnUiThread(() -> toast("Presupuesto semanal guardado."));
                            } catch (Exception error) {
                                runOnUiThread(() -> showError("No se pudo guardar el presupuesto."));
                            }
                        });
                    } catch (NumberFormatException error) {
                        showError("Escribe un importe válido.");
                    }
                }).show();
    }

    private void captureReceipt() {
        if (getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) == false) {
            showError("No se detectó una cámara en este dispositivo.");
            return;
        }
        try {
            File pictures = getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES);
            if (pictures == null) {
                showError("El almacenamiento privado no está disponible.");
                return;
            }
            File directory = new File(pictures, "Receipts");
            if (!directory.exists() && !directory.mkdirs()) {
                showError("No se pudo preparar el almacenamiento para el ticket.");
                return;
            }
            pendingReceipt = File.createTempFile("receipt_", ".jpg", directory);
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", pendingReceipt);
            cameraLauncher.launch(uri);
        } catch (Exception error) {
            showError("No se pudo abrir la cámara: " + error.getLocalizedMessage());
        }
    }

    private void syncExpenses(FirebaseUser user) {
        setLoading(true, "Sincronizando con Firebase...");
        executor.execute(() -> ExpenseSync.sync(user.getUid(), database, executor, error ->
                runOnUiThread(() -> {
                    setLoading(false, "");
                    if (error != null) {
                        showError("Error al sincronizar: " + error.getLocalizedMessage());
                    } else {
                        statusText.setText("Sincronización completada.");
                        loadExpenses();
                    }
                })));
    }

    private void scheduleNotifications() {
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                BudgetNotificationWorker.class, 24, TimeUnit.HOURS).build();
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("weekly-budget-check",
                ExistingPeriodicWorkPolicy.KEEP, request);
    }

    private EditText editText(String hint, int inputType) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setInputType(inputType);
        return field;
    }

    private void addLabel(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(Color.DKGRAY);
        label.setPadding(0, dp(8), 0, dp(8));
        root.addView(label, matchWrap());
    }

    private void addButton(String label, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(listener);
        root.addView(button, matchWrap());
    }

    private void addButton(LinearLayout parent, String label, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(listener);
        parent.addView(button, matchWrap());
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private String currency(double value) {
        return NumberFormat.getCurrencyInstance(new Locale("es", "MX")).format(value);
    }

    private void setLoading(boolean loading, String message) {
        if (progress != null) progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (statusText != null && message != null) statusText.setText(message);
    }

    private void showError(String message) {
        if (statusText != null) statusText.setText(message);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
