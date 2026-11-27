package com.example.gastos.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "sync_deletions")
public class SyncDeletion {
    @PrimaryKey
    @NonNull
    public String syncId;

    public SyncDeletion(@NonNull String syncId) {
        this.syncId = syncId;
    }
}
