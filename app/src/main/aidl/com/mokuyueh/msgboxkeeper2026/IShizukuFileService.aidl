// 透過 Shizuku 在「ADB 身分」下執行的小服務：列出與打開 LINE 資料夾裡的檔案
package com.mokuyueh.msgboxkeeper2026;

interface IShizukuFileService {
    // Shizuku 規定的結束方法編號
    void destroy() = 16777114;

    // 列出資料夾：每行「縮圖時間 檔案時間 大小 種類 檔名」；資料夾不存在回傳 "!missing"，不能讀回傳 "!denied"
    String list(String dir) = 1;

    // 以唯讀方式打開一個檔案
    ParcelFileDescriptor open(String path) = 2;
}
