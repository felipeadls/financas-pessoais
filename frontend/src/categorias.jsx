import {
  ArrowLeftRight, Bike, Bus, CarFront, CircleHelp, Clapperboard, CreditCard, Ellipsis, GraduationCap, HandCoins, HeartPulse, House, Layers,
  PiggyBank, QrCode, ReceiptText, RefreshCw, Scale, Send, ShoppingBag, ShoppingCart, Smartphone, UtensilsCrossed, Wallet,
} from 'lucide-react';

// Ícone e matiz de cada categoria. A cor só ajuda a reconhecer: o nome sempre aparece junto.
const APARENCIA = {
  MERCADO: [ShoppingCart, 145],
  RESTAURANTES: [UtensilsCrossed, 40],
  TRANSPORTE: [Bus, 250],
  APPS_DE_COMIDA: [Bike, 20],
  CORRIDAS: [CarFront, 265],
  // Pedaços da fatura que não são categoria
  PARCELA: [Layers, 40],
  VARIAVEL: [Smartphone, 85],
  SEM_DETALHE: [CircleHelp, 240],
  AJUSTES: [Scale, 240],
  CASA: [House, 85],
  SAUDE: [HeartPulse, 15],
  EDUCACAO: [GraduationCap, 280],
  ASSINATURAS: [RefreshCw, 310],
  COMPRAS: [ShoppingBag, 345],
  LAZER: [Clapperboard, 195],
  PIX: [Send, 200],
  PIX_CREDITO: [QrCode, 200],
  FATURA_PARCELADA: [ReceiptText, 40],
  OUTROS: [Ellipsis, 240],
  SALARIO: [Wallet, 160],
  OUTRAS_ENTRADAS: [HandCoins, 160],
  PAGAMENTO_FATURA: [CreditCard, 240],
  INVESTIMENTOS: [PiggyBank, 240],
  ENTRE_CONTAS: [ArrowLeftRight, 240],
};

export function IconeCategoria({ codigo }) {
  const [Icone, matiz] = APARENCIA[codigo] ?? [Ellipsis, 240];
  return (
    <span className="icone" style={{ '--matiz': matiz }} aria-hidden="true">
      <Icone size={20} strokeWidth={2} />
    </span>
  );
}
