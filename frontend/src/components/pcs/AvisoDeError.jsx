export default function AvisoDeError({ mensaje }) {
  if (!mensaje) return null;
  return (
    <div role="alert" className="rounded-btn border border-warning bg-s1 px-[16px] py-[12px] text-[.88rem] text-warning">
      {mensaje}
    </div>
  );
}
