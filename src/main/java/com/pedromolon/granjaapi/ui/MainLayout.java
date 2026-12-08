package com.pedromolon.granjaapi.ui;

import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;

public class MainLayout extends AppLayout {

    public MainLayout() {
        var menu = new SideNav();
        menu.addItem(new SideNavItem("Lotes", LotesView.class));

        addToNavbar(new DrawerToggle(), new H1("GranjaApi"));
        addToDrawer(menu);
        setPrimarySection(Section.NAVBAR);
    }
}
