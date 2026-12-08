package com.pedromolon.granjaapi.ui;

import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

@Route(value = "", layout = MainLayout.class)
@PageTitle("Lotes")
public class LotesView extends VerticalLayout {

    public LotesView() {
        add(new H2("Lotes"), new Paragraph("Em construção"));
    }
}
