package com.example.gastos.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface CategoryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertDefault(Category category);

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    Category findById(long id);
}
