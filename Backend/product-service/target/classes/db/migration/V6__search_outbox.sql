-- Coalesce changes per product; no FK so deletions can also be delivered.
CREATE SEQUENCE product_search_revision;
CREATE TABLE product_search_outbox (
    product_id BIGINT PRIMARY KEY,
    revision BIGINT NOT NULL DEFAULT nextval('product_search_revision'),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- ID 0 requests an initial/full rebuild, delivered by the same worker.
INSERT INTO product_search_outbox(product_id) VALUES (0);

-- Same Vietnamese folding as search indexing, without an extension dependency.
CREATE FUNCTION gymstore_search_normalize(value TEXT) RETURNS TEXT
LANGUAGE SQL IMMUTABLE PARALLEL SAFE AS $$
    SELECT translate(lower(coalesce(value, '')), 'àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ', 'aaaaaaaaaaaaaaaaaeeeeeeeeeeeiiiiiooooooooooooooooouuuuuuuuuuuyyyyyd')
$$;
