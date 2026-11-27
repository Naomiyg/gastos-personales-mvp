package com.example.gastos.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.util.UUID;

@Entity(tableName = "expenses",
        foreignKeys = @ForeignKey(entity = Category.class, parentColumns = "id",
                childColumns = "categoryId", onDelete = ForeignKey.RESTRICT),
        indices = {@Index("categoryId")})
public class Expense {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String syncId;

    public long categoryId;
    public long updatedAt;
    public long occurredAt;

    @NonNull
    public String amountCipher;

    @NonNull
    public String descriptionCipher;

    @NonNull
    public String receiptPathCipher;

    public Expense(long categoryId, long updatedAt, long occurredAt, @NonNull String amountCipher,
                   @NonNull String descriptionCipher, @NonNull String receiptPathCipher) {
        this.categoryId = categoryId;
        this.syncId = UUID.randomUUID().toString();
        this.updatedAt = updatedAt;
        this.occurredAt = occurredAt;
        this.amountCipher = amountCipher;
        this.descriptionCipher = descriptionCipher;
        this.receiptPathCipher = receiptPathCipher;
    }
}
