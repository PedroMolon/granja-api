package com.pedromolon.granjaapi;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

/** Limpeza do banco para os testes de integração que commitam dados. */
final class BancoDeTestes {

    private BancoDeTestes() {
    }

    static void limpar(JdbcTemplate jdbc) {
        List<String> tabelas = jdbc.queryForList("""
                SELECT quote_ident(tablename) FROM pg_tables
                WHERE schemaname = 'public' AND tablename <> 'flyway_schema_history'
                """, String.class);
        if (!tabelas.isEmpty()) {
            jdbc.execute("TRUNCATE " + String.join(", ", tabelas) + " RESTART IDENTITY CASCADE");
        }
    }
}
