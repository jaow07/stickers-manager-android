package com.jaow.stickermanager.shizuku;

import android.os.ParcelFileDescriptor;
import java.util.List;

interface IFileService {
    void destroy() = 16777114;
    boolean exists(String path) = 1;
    List<String> listWebp(String dirPath) = 2;
    ParcelFileDescriptor openRead(String path) = 3;
    boolean deleteFile(String path) = 4;
}
