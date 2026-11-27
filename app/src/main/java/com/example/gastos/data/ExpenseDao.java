package com.example.gastos.data;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import java.util.List;

@Dao
public interface ExpenseDao {
    @Transaction
    @Query("SELECT * FROM expenses ORDER BY updatedAt DESC")
    List<ExpenseWithCategory> getAllWithCategory();

    @Query("SELECT * FROM expenses ORDER BY updatedAt DESC")
    List<Expense> getAll();

    @Insert
    long insert(Expense expense);

    @Update
    int update(Expense expense);

    @Delete
    int delete(Expense expense);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(Expense expense);

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    Expense findById(long id);

    @Query("SELECT * FROM expenses WHERE syncId = :syncId LIMIT 1")
    Expense findBySyncId(String syncId);

}
