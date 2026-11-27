package com.example.gastos.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface BudgetDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void save(Budget budget);

    @Query("SELECT * FROM budgets")
    List<Budget> getAll();

    @Query("SELECT * FROM budgets WHERE id = :id LIMIT 1")
    Budget findById(long id);
}
