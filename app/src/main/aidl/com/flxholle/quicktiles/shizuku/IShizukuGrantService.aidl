package com.flxholle.quicktiles.shizuku;

interface IShizukuGrantService {
    void destroy() = 16777114;
    int grantPermission(String packageName, String permission) = 1;
}
