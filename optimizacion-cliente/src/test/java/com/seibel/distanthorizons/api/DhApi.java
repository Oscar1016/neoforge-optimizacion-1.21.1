package com.seibel.distanthorizons.api;

import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig;

public final class DhApi {
    private DhApi() {
    }

    public static final class Delayed {
        public static IDhApiConfig configs;

        private Delayed() {
        }
    }
}
