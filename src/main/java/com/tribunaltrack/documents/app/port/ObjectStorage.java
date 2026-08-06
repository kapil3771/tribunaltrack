package com.tribunaltrack.documents.app.port;

import com.tribunaltrack.documents.domain.vo.StorageKey;

public interface ObjectStorage {
    void put(StorageKey key, byte[] content);
    byte[] get(StorageKey key);
}
