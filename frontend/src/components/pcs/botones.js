const BASE = 'inline-flex min-h-[48px] items-center justify-center rounded-btn px-[20px] text-[.9rem] font-bold '
  + 'focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary '
  + 'disabled:cursor-not-allowed';

export const BOTON_PRIMARIO = `${BASE} cursor-pointer bg-primary text-on-accent hover:bg-primary2 `
  + 'disabled:bg-s3 disabled:text-t3';
export const BOTON_NEUTRO = `${BASE} cursor-pointer border-[1.5px] border-t1 bg-transparent text-t1 hover:bg-s2 `
  + 'disabled:opacity-60';
export const BOTON_OSCURO = `${BASE} cursor-pointer disabled:opacity-60`;
