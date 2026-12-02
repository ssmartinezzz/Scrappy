export function trackUnhandledRejections() {
  const seen = [];
  const onRejection = reason => { seen.push(reason); };
  process.on('unhandledRejection', onRejection);
  return {
    seen,
    async settle() { await new Promise(resolve => setTimeout(resolve, 20)); },
    stop() { process.off('unhandledRejection', onRejection); },
  };
}
