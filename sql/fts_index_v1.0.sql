-- Apply to v0.1 documents table (only once)
ALTER TABLE documents ADD COLUMN search_vector TSVECTOR
GENERATED ALWAYS AS (to_tsvector('simple', coalesce(title, '') || ' ' || coalesce(content, ''))) STORED;
CREATE INDEX idx_documents_fts ON documents USING GIN (search_vector);
ANALYZE documents;
