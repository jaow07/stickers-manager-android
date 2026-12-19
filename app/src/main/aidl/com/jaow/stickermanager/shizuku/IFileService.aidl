package com.jaow.stickermanager.shizuku;

import android.os.ParcelFileDescriptor;
import java.util.List;

interface IFileService {
    void destroy() = 16777114;
    boolean exists(String path);
    List<String> listWebp(String dirPath);
    ParcelFileDescriptor openRead(String path);
    boolean deleteFile(String path);
}
