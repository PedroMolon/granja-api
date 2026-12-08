package com.pedromolon.granjaapi.ui;

import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.spring.security.AuthenticationContext;
import jakarta.annotation.security.PermitAll;

@PermitAll
public class MainLayout extends AppLayout {

    public MainLayout(AuthenticationContext autenticacao) {
        var menu = new SideNav();
        menu.addItem(new SideNavItem("Lotes", LotesView.class));

        var sair = new Button("Sair", evento -> autenticacao.logout());
        sair.getStyle().set("margin-left", "auto").set("margin-right", "var(--lumo-space-m)");

        addToNavbar(new DrawerToggle(), new H1("GranjaApi"), sair);
        addToDrawer(menu);
        setPrimarySection(Section.NAVBAR);
    }
}
