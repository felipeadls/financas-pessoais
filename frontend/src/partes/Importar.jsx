import { Upload } from 'lucide-react';

export default function Importar({ ocupado, aoEnviar }) {
  return (
    <label className="botao importar" aria-disabled={ocupado}>
      <Upload size={18} aria-hidden="true" />
      {ocupado ? 'Importando…' : 'Importar extrato'}
      <input type="file" multiple accept=".ofx,.csv" disabled={ocupado}
        onChange={(e) => {
          aoEnviar([...e.target.files]);
          e.target.value = '';
        }} />
    </label>
  );
}
