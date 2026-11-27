package com.example.gastos.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface SyncDeletionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void add(SyncDeletion deletion);

    @Query("SELECT syncId FROM sync_deletions")
    List<String> getAllIds();

    @Query("DELETE FROM sync_deletions WHERE syncId IN (:ids)")
    void remove(List<String> ids);
}
