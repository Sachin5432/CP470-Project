package com.example.laurierpathway.data.repository;

/**
 * How the repository hands back a result. The database work runs in the background,
 * and when it is done one of these two methods is called on the main thread.
 */
public interface DataCallback<T> {
    void onSuccess(T result);
    void onError(Exception e);
}
