package com.onestroke.onestroke.storage;

import java.io.InputStream;

public interface ObjectStorageGateway {

    void put(String objectKey, InputStream inputStream);

    void delete(String objectKey);
}
