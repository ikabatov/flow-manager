package ru.ik.flowmanager.exception;

public class FileStorageException extends RuntimeException {
    public FileStorageException(String message, Throwable ex) {
        super(message, ex);
    }
}
