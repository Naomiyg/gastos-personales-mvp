package com.example.gastos.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "categories")
public class Category {
    @PrimaryKey
    public long id;

    @NonNull
    public String name;

    public Category(long id, @NonNull String name) {
        this.id = id;
        this.name = name;
    }
}
