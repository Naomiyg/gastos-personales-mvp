package com.example.gastos.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "budgets",
        foreignKeys = @ForeignKey(entity = Category.class, parentColumns = "id",
                childColumns = "categoryId", onDelete = ForeignKey.RESTRICT),
        indices = {@Index("categoryId")})
public class Budget {
    @PrimaryKey
    public long id;

    public long categoryId;
    public long updatedAt;

    @NonNull
    public String weeklyLimitCipher;

    public Budget(long id, long categoryId, long updatedAt, @NonNull String weeklyLimitCipher) {
        this.id = id;
        this.categoryId = categoryId;
        this.updatedAt = updatedAt;
        this.weeklyLimitCipher = weeklyLimitCipher;
    }
}
