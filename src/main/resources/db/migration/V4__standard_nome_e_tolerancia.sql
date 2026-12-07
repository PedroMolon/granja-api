ALTER TABLE tb_standard DROP CONSTRAINT tb_standard_empresa_id_nome_key;

CREATE UNIQUE INDEX ux_standard_empresa_nome ON tb_standard (empresa_id, upper(btrim(nome)));

ALTER TABLE tb_standard
    ADD CONSTRAINT ck_standard_nome_nao_vazio CHECK (btrim(nome) <> ''),
    ADD CONSTRAINT ck_standard_tolerancia_maxima CHECK (tolerancia_percentual <= 100);
