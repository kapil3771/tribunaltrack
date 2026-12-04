package com.tribunaltrack.documents.infra.storage;

import com.tribunaltrack.documents.app.port.ObjectStorage;
import com.tribunaltrack.documents.domain.vo.StorageKey;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.documents.storage.type", havingValue = "memory", matchIfMissing = true)
public class InMemoryObjectStorage implements ObjectStorage {
    private final Map<String, byte[]> objects = new ConcurrentHashMap<>();
    public void put(StorageKey key, byte[] content) { objects.put(key.value(), Arrays.copyOf(content, content.length)); }
    public byte[] get(StorageKey key) {
        byte[] content=objects.get(key.value()); if(content==null) throw new IllegalStateException("Object not found: "+key.value());
        return Arrays.copyOf(content,content.length);
    }
}
