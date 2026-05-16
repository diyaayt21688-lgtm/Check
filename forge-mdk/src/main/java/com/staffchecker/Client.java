package com.staffchecker;

import com.staffchecker.modules.ModuleManager;

public class Client {
    public static final String NAME = "Johnn Rise Up";
    public static final String VERSION = "1.0";
    
    public static Client instance = new Client();
    public ModuleManager moduleManager;

    public void start() {
        moduleManager = new ModuleManager();
        System.out.println("[" + NAME + "] Client Started.");
    }
}
