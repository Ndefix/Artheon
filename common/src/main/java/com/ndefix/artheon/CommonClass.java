package com.ndefix.artheon;

import com.ndefix.artheon.platform.Services;

public class CommonClass {

    public static void init() {
        Constants.LOG.info("{} initialised on {} ({} environment)",
                Constants.MOD_NAME, Services.PLATFORM.getPlatformName(), Services.PLATFORM.getEnvironmentName());
    }
}