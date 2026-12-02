\set ON_ERROR_STOP on
DO $$
BEGIN
  IF current_database() NOT LIKE 'perf\_%' THEN
    RAISE EXCEPTION 'rechazado: % no es una base de perf (perf_*); estos scripts borran y siembran a lo bestia',
      current_database();
  END IF;
END
$$;
