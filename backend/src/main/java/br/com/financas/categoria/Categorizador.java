package br.com.financas.categoria;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import br.com.financas.extrato.Conta;
import br.com.financas.extrato.Lancamento;
import br.com.financas.extrato.Texto;

/** Regras de fábrica. As regras criadas pelo usuário têm prioridade e são aplicadas antes, no serviço. */
public final class Categorizador {

    /**
     * Cada termo casa com o começo de uma palavra; termine com espaço para exigir a palavra inteira.
     * A ordem importa: a primeira categoria que casar vence ("uber eats" antes de "uber").
     */
    private static final Map<Categoria, List<String>> TERMOS = new LinkedHashMap<>();

    static {
        TERMOS.put(Categoria.RESTAURANTES, List.of("uber eats", "ubereats", "rappi",
            "ze delivery", "restaurante", "lanchonete", "pizza", "burger", "hamburg", "mcdonald", "mc donald",
            "burger king", "bk ", "subway", "habib", "giraffas", "padaria", "panificadora", "cafeteria", "cafe ",
            "sorvete", "acai", "churrasc", "sushi", "bar ", "outback", "spoleto", "lanches"));
        TERMOS.put(Categoria.ASSINATURAS, List.of("netflix", "spotify", "disney", "hbo", "prime video",
            "amazonprime", "amazon prime", "youtube", "google one", "icloud", "apple com bill", "globoplay",
            "deezer", "crunchyroll", "openai", "chatgpt", "claude ai", "anthropic", "github", "canva",
            "microsoft 365", "nucel"));
        TERMOS.put(Categoria.COMPRAS, List.of("mercado livre", "mercadolivre", "mercado pago", "mercadopago",
            "amazon", "shopee", "shein", "aliexpress", "magalu", "magazine luiza", "magazineluiza", "americanas",
            "casas bahia", "kabum", "renner", "riachuelo", "c a modas", "centauro", "netshoes", "havan", "zara",
            "pernambucanas", "lojas"));
        TERMOS.put(Categoria.MERCADO, List.of("supermercado", "mercado", "mercearia", "hortifruti", "atacadao",
            "assai", "carrefour", "pao de acucar", "extra ", "savegnago", "tenda atacado", "sams club", "acougue",
            "sacolao", "minimercado", "oxxo", "atacadista"));
        TERMOS.put(Categoria.TRANSPORTE, List.of("cabify",
            "posto ", "auto posto", "ipiranga", "shell", "petrobras", "combustive", "estacionamento", "estapar",
            "sem parar", "semparar", "veloe", "conectcar", "pedagio", "metro ", "cptm", "bilhete unico", "sptrans",
            "blablacar", "buser", "clickbus", "viacao", "oficina", "auto pecas"));
        TERMOS.put(Categoria.SAUDE, List.of("farmacia", "drogaria", "drogasil", "droga ", "raia ", "pague menos",
            "hospital", "clinica", "laboratorio", "odonto", "dentista", "unimed", "psicolog", "academia",
            "smart fit", "smartfit", "gympass", "wellhub"));
        TERMOS.put(Categoria.EDUCACAO, List.of("alura", "caelum", "casa do codigo", "udemy", "coursera", "faculdade", "universidade", "escola",
            "colegio", "curso", "livraria", "papelaria", "hotmart"));
        TERMOS.put(Categoria.CASA, List.of("aluguel", "condominio", "imobiliaria", "cpfl", "enel", "elektro",
            "sabesp", "saae", "energia", "comgas", "claro", "vivo ", "tim ", "telefonica", "internet", "telecom",
            "leroy merlin", "material de construcao", "iptu"));
        TERMOS.put(Categoria.LAZER, List.of("cinema", "cinemark", "cinepolis", "ingresso", "sympla", "eventim",
            "steam", "playstation", "xbox", "nintendo", "riot", "epic games", "airbnb", "booking", "hotel",
            "decolar", "latam", "gol linhas", "azul linhas"));
    }

    /** Marcas inconfundíveis, procuradas em qualquer parte do texto: o banco costuma colar outras palavras nelas. */
    private static final List<String> MARCAS_DE_ASSINATURA = List.of("netflix", "primevideo", "prime video",
        "amazonprime", "amazon prime", "spotify", "disneyplus", "hbomax", "globoplay", "hostinger", "youtubepremium");

    /** Gastos que a pessoa acompanha um a um. Uberlândia e Uberaba são cidades; Uber Eats era entrega de comida. */
    private static final Map<Categoria, Pattern> ACOMPANHADAS = new EnumMap<>(Map.of(
        Categoria.APPS_DE_COMIDA, Pattern.compile("ifood| ifd |99 ?food"),
        Categoria.UBER, Pattern.compile(" uber(?!land|aba| ?eats)"),
        Categoria.CORRIDAS_99, Pattern.compile("^ 99 $| 99 ?(app|pop|ride|taxi|moto|corrida|tecnologia|99)")));

    private Categorizador() {
    }

    public static Set<Categoria> acompanhadas() {
        return ACOMPANHADAS.keySet();
    }

    /** A categoria do aplicativo, se a descrição for de um deles. */
    public static Optional<Categoria> acompanhada(String descricao) {
        String texto = " " + Texto.normalizar(descricao) + " ";
        return ACOMPANHADAS.entrySet().stream().filter(e -> e.getValue().matcher(texto).find())
            .map(Map.Entry::getKey).findFirst();
    }

    public static Categoria sugerir(Lancamento lancamento) {
        String texto = " " + Texto.normalizar(lancamento.descricao()) + " ";
        boolean entrada = lancamento.valor().signum() > 0;

        if (!entrada && MARCAS_DE_ASSINATURA.stream().anyMatch(texto::contains)) {
            return Categoria.ASSINATURAS;
        }

        if (lancamento.conta() == Conta.CARTAO_CREDITO) {
            // Outra entrada no cartão é estorno: fica na categoria da loja e abate o gasto.
            if (entrada && tem(texto, "pagamento")) {
                return Categoria.PAGAMENTO_FATURA;
            }
            if (tem(texto, "parcelamento de fatura") || tem(texto, "fatura parcelada")) {
                return Categoria.FATURA_PARCELADA;
            }
            if (tem(texto, "pix ") || tem(texto, "transferencia")) {
                return Categoria.PIX_CREDITO;
            }
            Optional<Categoria> acompanhada = acompanhada(lancamento.descricao());
            if (acompanhada.isPresent()) {
                return acompanhada.get();
            }
            return porTermo(texto, Categoria.OUTROS);
        }

        if (tem(texto, "pagamento de fatura") || tem(texto, "pagamento da fatura")) {
            return Categoria.PAGAMENTO_FATURA;
        }
        if (tem(texto, "aplicacao") || tem(texto, "resgate") || tem(texto, "dinheiro guardado")
            || tem(texto, "dinheiro resgatado")) {
            return Categoria.INVESTIMENTOS;
        }
        if (lancamento.proprio()) {
            return Categoria.ENTRE_CONTAS;
        }
        // Pix no crédito: o valor entra do cartão e sai em seguida. O gasto já está na fatura.
        if (entrada && tem(texto, "valor adicionado")) {
            return Categoria.ENTRE_CONTAS;
        }
        if (entrada) {
            return tem(texto, "salario") ? Categoria.SALARIO : Categoria.OUTRAS_ENTRADAS;
        }
        // Vale também para Pix: pago pela conta, continua sendo gasto com o aplicativo
        Optional<Categoria> acompanhada = acompanhada(lancamento.descricao());
        if (acompanhada.isPresent()) {
            return acompanhada.get();
        }
        // Pix para pessoas não passa pelos termos: "João Mercado" não é um supermercado.
        if (tem(texto, "transferencia") || tem(texto, "pix")) {
            return Categoria.PIX;
        }
        return porTermo(texto, Categoria.OUTROS);
    }

    /**
     * Identifica com quem foi o lançamento, para que uma correção valha para todos os iguais.
     * Tira o número da parcela e, na conta, os dados bancários depois do nome.
     */
    public static String estabelecimento(String descricao) {
        String semParcela = descricao.replaceAll("(?i)\\s*-?\\s*parcela\\s+\\d+\\s*/\\s*\\d+", "");
        String[] partes = semParcela.split(" - ");
        String principal = partes.length > 2 ? partes[0] + " " + partes[1] : semParcela;
        String normalizado = Texto.normalizar(principal);
        return normalizado.length() > 200 ? normalizado.substring(0, 200) : normalizado;
    }

    private static Categoria porTermo(String texto, Categoria padrao) {
        for (var entrada : TERMOS.entrySet()) {
            if (entrada.getValue().stream().anyMatch(termo -> tem(texto, termo))) {
                return entrada.getKey();
            }
        }
        return padrao;
    }

    private static boolean tem(String texto, String termo) {
        return texto.contains(" " + termo);
    }
}
