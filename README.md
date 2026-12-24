# Finanças pessoais

Importa o extrato da conta e a fatura do cartão (OFX ou CSV), separa os gastos por categoria e mostra para onde foi o dinheiro de cada mês.

## Lançamentos na hora

O banco só envia as compras uma vez por dia. Para não esperar, há dois caminhos: o botão **Lançar** e a automação da Carteira do iPhone, configurada na aba **Ajustes**. Ela chama `POST /api/celular/compras` com uma chave que só permite acrescentar compras; o app guarda apenas o resumo dela. Quando o banco envia a compra (mesma conta, mesmo valor, até 7 dias depois), a versão oficial substitui a provisória.

## Rodar

Precisa do Java 21 ou mais novo. A tela já vem compilada, então o Node só é necessário para alterá-la.

No IntelliJ: abra a pasta `backend`, espere baixar as dependências e execute `FinancasApplication`.

Ou pelo terminal, com o Maven instalado:

```
cd backend
mvn spring-boot:run
```

Abra http://localhost:8080 e crie seu acesso. O primeiro cadastro é o único: depois dele, ninguém mais consegue criar conta.

Para testar sem usar seus dados, importe os dois arquivos fictícios da pasta `exemplos`. Para recomeçar do zero, pare o sistema e apague a pasta `dados`.

## Testes

```
cd backend
mvn test
```

## Alterar a tela

Com o back-end rodando:

```
cd frontend
npm install
npm run dev
```

Abra http://localhost:5173. Ao terminar, `npm run build` leva a tela para dentro do back-end.

## Usar PostgreSQL

O padrão é o H2, que grava em um arquivo na pasta `dados`. Para usar PostgreSQL, crie o banco `financas` e inicie com estas variáveis:

```
SPRING_PROFILES_ACTIVE=postgres
DB_USUARIO=postgres
DB_SENHA=sua-senha
```

## Publicar na Vercel

O `Dockerfile` compila a tela, roda os testes e monta o servidor. O projeto precisa de:

1. O repositório do GitHub conectado, com o framework Container.
2. Um banco Neon, criado na aba Storage e conectado ao projeto. As variáveis entram sozinhas.

Para a sincronização automática, crie em Settings → Environment Variables, como sensíveis: `PLUGGY_CLIENT_ID`, `PLUGGY_CLIENT_SECRET` e `PLUGGY_ITEM_ID`. Depois publique de novo.

O app busca os lançamentos uma vez por dia, e também ao ser aberto se a última busca tiver mais de 10 minutos. Isso não traz compras na hora: o Meu Pluggy recebe os dados do banco a cada 24 horas, e o app só enxerga o que já chegou lá.

Cada push na `main` publica uma versão nova. Se um teste falhar, a versão anterior continua no ar.

## Como funciona

| Pacote | Responsabilidade |
|---|---|
| `extrato` | Lê os arquivos e gera a chave que evita duplicados. Java puro, sem Spring |
| `categoria` | Lista de categorias e regras que sugerem uma para cada lançamento |
| `transacao` | Banco de dados, serviços e API |
| `usuario` | Cadastro único e bloqueio após 5 senhas erradas |
| `pluggy` | Busca automática no banco pelo Open Finance |
| `fatura` | Faturas do cartão: composição, pagamentos e o que falta pagar |
| `parcelamento` | Junta as parcelas de cada compra e calcula o que falta |
| `config` | Regras de acesso |

- **Duplicados:** importar o mesmo período de novo só acrescenta o que falta, inclusive entre arquivo e busca automática.
- **Categorias:** ao corrigir uma, dá para aplicar aos lançamentos iguais. A regra fica salva e vale para os próximos.
- **Fora do total:** pagamento de fatura, fatura parcelada e investimentos aparecem, mas não somam nos gastos. As compras do cartão já são contadas uma a uma.
- **Pix:** tem total próprio, separado dos gastos.
- **Mês:** uma compra no cartão conta no mês da data que está na fatura, e não no mês do pagamento.

## Segurança

No computador, o sistema só aceita acesso local. A senha é guardada cifrada. A pasta `dados` tem seus lançamentos sem criptografia e está no `.gitignore`: não a envie para o GitHub.
