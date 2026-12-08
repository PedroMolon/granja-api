ALTER TABLE tb_empresa DROP CONSTRAINT tb_empresa_nome_key;

CREATE UNIQUE INDEX ux_empresa_nome ON tb_empresa (upper(btrim(nome)));

ALTER TABLE tb_empresa
    ADD CONSTRAINT ck_empresa_nome_nao_vazio CHECK (btrim(nome) <> '');
