package com.capkarr.filemanager;

// Runs inside Shizuku's privileged process (shell uid), so it can reach
// Android/data, Android/obb and install APKs silently.
interface IFileService {
    // Shizuku calls this transaction code to tear the service down.
    void destroy() = 16777114;

    void exit() = 1;

    // Each entry: "<d|f>|<size>|<lastModified>|<name>"
    List<String> list(String path) = 2;

    boolean delete(String path) = 3;

    boolean rename(String from, String to) = 4;

    boolean mkdirs(String path) = 5;

    boolean copy(String from, String to) = 6;

    String exec(String command) = 7;

    boolean exists(String path) = 8;
}
