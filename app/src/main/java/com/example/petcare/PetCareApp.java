package com.example.petcare;

import android.app.Application;
import android.content.Context;

// guarda o contexto do app
public class PetCareApp extends Application {

    private static PetCareApp instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
    }

    public static Context get() {
        return instance;
    }
}
