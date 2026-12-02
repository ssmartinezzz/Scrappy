DROP FUNCTION IF EXISTS sp_soft_delete_ausentes(text[], text);

CREATE OR REPLACE FUNCTION sp_soft_delete_ausentes(p_urls text[], p_now text, p_sitios text[])
RETURNS INTEGER AS $$
DECLARE
    v_count INTEGER;
BEGIN
    UPDATE productos
    SET activo = false, touched_at = p_now::timestamptz
    WHERE activo AND sitio = ANY(p_sitios) AND NOT (url = ANY(p_urls));
    GET DIAGNOSTICS v_count = ROW_COUNT;
    RETURN v_count;
END;
$$ LANGUAGE plpgsql;
