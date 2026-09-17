package com.onestroke.onestroke.storage;

import java.io.InputStream;

public interface ObjectStorageGateway {

    void put(String objectKey, InputStream inputStream);

    byte[] get(String objectKey);

    void delete(String objectKey);
}
