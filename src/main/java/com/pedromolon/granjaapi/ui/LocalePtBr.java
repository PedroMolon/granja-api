package com.pedromolon.granjaapi.ui;

import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class LocalePtBr implements VaadinServiceInitListener {

    static final Locale PT_BR = Locale.of("pt", "BR");

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.getSource().addUIInitListener(inicio -> inicio.getUI().setLocale(PT_BR));
    }
}
