package br.app.lingo.domain.nutrition

/**
 * Food-, preparation-, and utensil-specific household measure conversions
 * extracted from IBGE POF 2008-2009 (Tabela de Medidas Referidas para os Alimentos
 * Consumidos no Brasil, 2011), plus USDA SR Legacy FDC 173647 for drinking water.
 *
 * Universal utensil weights are never used; foods without a verified official
 * household measure remain in grams or milliliters.
 */
data class HouseholdMeasure(
    val foodId: String,
    val preparation: String,
    val utensil: String,
    val unitLabel: String,
    val gramsPerUnit: Double,
    val sourceCitation: String
) {
    init {
        require(foodId.isNotBlank())
        require(preparation.isNotBlank())
        require(utensil.isNotBlank())
        require(unitLabel.isNotBlank())
        require(gramsPerUnit.isFinite() && gramsPerUnit > 0.0)
        require(sourceCitation.isNotBlank())
    }
}

object HouseholdMeasures {
    val all: List<HouseholdMeasure> = listOf(
        HouseholdMeasure("T3", "Cozido em água", "Colher de arroz/servir", "colher de arroz", 45.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6300101, p. 35)"),
        HouseholdMeasure("T3", "Cozido em água", "Colher de sopa", "colher de sopa", 25.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6300101, p. 35)"),
        HouseholdMeasure("T3", "Cozido em água", "Colher de sobremesa", "colher de sobremesa", 12.5, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6300101, p. 35)"),
        HouseholdMeasure("T3", "Cozido em água", "Colher de chá", "colher de chá", 6.3, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6300101, p. 35)"),
        HouseholdMeasure("T3", "Cozido em água", "Escumadeira", "escumadeira", 85.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6300101, p. 35)"),
        HouseholdMeasure("T3", "Cozido em água", "Concha média", "concha", 100.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6300101, p. 35)"),
        HouseholdMeasure("T3", "Cozido em água", "Porção (Guia Alimentar)", "porção", 125.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6300101, p. 35)"),
        HouseholdMeasure("T7", "Flocos crus", "Colher de sopa", "colher de sopa", 15.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6500401, p. 74)"),
        HouseholdMeasure("T7", "Flocos crus", "Colher de sobremesa", "colher de sobremesa", 7.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6500401, p. 74)"),
        HouseholdMeasure("T7", "Flocos crus", "Colher de chá", "colher de chá", 2.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6500401, p. 74)"),
        HouseholdMeasure("T7", "Flocos crus", "Colher de café", "colher de café", 1.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6500401, p. 74)"),
        HouseholdMeasure("T7", "Flocos crus", "Colher de arroz/servir", "colher de servir (2 c. sopa)", 30.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6500401, p. 74)"),
        HouseholdMeasure("T13", "Pronto para consumo", "Biscoito unidade", "unidade", 5.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8002201, p. 397)"),
        HouseholdMeasure("T13", "Pronto para consumo", "Porção (Guia Alimentar)", "porção", 32.5, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8002201, p. 396)"),
        HouseholdMeasure("T13", "Pronto para consumo", "Pacote", "pacote", 200.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8002201, p. 396)"),
        HouseholdMeasure("T53", "Pão de trigo pronto", "Pão francês unidade", "unidade", 50.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8000105, p. 393)"),
        HouseholdMeasure("T53", "Pão de trigo pronto", "Metade de unidade", "metade", 25.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8000105, p. 393)"),
        HouseholdMeasure("T78", "Crua", "Folha média", "folha", 10.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6700101, p. 104)"),
        HouseholdMeasure("T78", "Crua", "Colher de sopa", "colher de sopa (picada)", 8.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6700101, p. 104)"),
        HouseholdMeasure("T78", "Crua", "Pires de folha", "pires", 20.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6700101, p. 104)"),
        HouseholdMeasure("T78", "Crua", "Prato de sobremesa", "prato de sobremesa", 30.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6700101, p. 104)"),
        HouseholdMeasure("T91", "Cozida, sem gordura adicionada", "Unidade média", "unidade média", 140.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6400101, p. 46)"),
        HouseholdMeasure("T91", "Cozida, sem gordura adicionada", "Unidade pequena", "unidade pequena", 70.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6400101, p. 46)"),
        HouseholdMeasure("T91", "Cozida, sem gordura adicionada", "Metade de unidade média", "metade", 70.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6400101, p. 46)"),
        HouseholdMeasure("T91", "Cozida, sem gordura adicionada", "Colher de sopa", "colher de sopa", 30.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6400101, p. 46)"),
        HouseholdMeasure("T91", "Cozida, sem gordura adicionada", "Colher de arroz/servir", "colher de arroz", 60.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6400101, p. 45)"),
        HouseholdMeasure("T91", "Cozida, sem gordura adicionada", "Escumadeira", "escumadeira", 80.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6400101, p. 46)"),
        HouseholdMeasure("T91", "Cozida, sem gordura adicionada", "Fatia", "fatia / pedaço", 16.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6400101, p. 46)"),
        HouseholdMeasure("T107", "Crua, pesada antes do refogado", "Unidade média", "unidade média", 70.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6705701, p. 148)"),
        HouseholdMeasure("T107", "Crua, pesada antes do refogado", "Unidade pequena", "unidade pequena", 30.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6705701, p. 148)"),
        HouseholdMeasure("T107", "Crua, pesada antes do refogado", "Metade de unidade média", "metade", 35.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6705701, p. 148)"),
        HouseholdMeasure("T107", "Crua, pesada antes do refogado", "Colher de sopa", "colher de sopa", 10.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6705701, p. 148)"),
        HouseholdMeasure("T107", "Crua, pesada antes do refogado", "Fatia", "fatia / rodela", 6.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6705701, p. 148)"),
        HouseholdMeasure("T157", "Cru, com sementes", "Unidade média", "unidade média", 100.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6705101, p. 143)"),
        HouseholdMeasure("T157", "Cru, com sementes", "Unidade pequena", "unidade pequena", 50.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6705101, p. 143)"),
        HouseholdMeasure("T157", "Cru, com sementes", "Metade de unidade média", "metade", 50.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6705101, p. 143)"),
        HouseholdMeasure("T157", "Cru, com sementes", "Fatia média", "fatia / rodela", 15.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6705101, p. 143)"),
        HouseholdMeasure("T157", "Cru, com sementes", "Colher de sopa", "colher de sopa", 30.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6705101, p. 143)"),
        HouseholdMeasure("T182", "Crua, sem casca", "Banana-prata unidade", "unidade média", 75.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6801101, p. 153)"),
        HouseholdMeasure("T182", "Crua, sem casca", "Banana-prata unidade pequena", "unidade pequena", 56.3, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6801101, p. 153)"),
        HouseholdMeasure("T182", "Crua, sem casca", "Metade de unidade", "metade", 37.5, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6801101, p. 152)"),
        HouseholdMeasure("T182", "Crua, sem casca", "Fatia", "fatia", 26.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6801101, p. 152)"),
        HouseholdMeasure("T200", "Crua, com casca", "Goiaba unidade média", "unidade média", 170.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6804201, p. 165)"),
        HouseholdMeasure("T200", "Crua, com casca", "Goiaba unidade pequena", "unidade pequena", 50.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6804201, p. 166)"),
        HouseholdMeasure("T200", "Crua, com casca", "Metade de unidade média", "metade", 85.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6804201, p. 165)"),
        HouseholdMeasure("T214", "Crua, parte comestível", "Laranja unidade média", "unidade média", 180.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6801801, p. 156)"),
        HouseholdMeasure("T214", "Crua, parte comestível", "Laranja unidade pequena", "unidade pequena", 90.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6801801, p. 156)"),
        HouseholdMeasure("T214", "Crua, parte comestível", "Gomo", "gomo", 18.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6801801, p. 156)"),
        HouseholdMeasure("T222", "Crua, com casca", "Maçã unidade média", "unidade média", 150.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6803001, p. 160)"),
        HouseholdMeasure("T222", "Crua, com casca", "Maçã unidade pequena", "unidade pequena", 90.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6803001, p. 160)"),
        HouseholdMeasure("T222", "Crua, com casca", "Metade de unidade média", "metade", 75.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6803001, p. 160)"),
        HouseholdMeasure("T222", "Crua, com casca", "Fatia", "fatia (1/4 unidade)", 37.5, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6803001, p. 160)"),
        HouseholdMeasure("T229", "Crua, parte comestível", "Manga unidade média", "unidade média", 140.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6803201, p. 162)"),
        HouseholdMeasure("T229", "Crua, parte comestível", "Manga unidade pequena", "unidade pequena", 60.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6803201, p. 162)"),
        HouseholdMeasure("T229", "Crua, parte comestível", "Metade de unidade média", "metade", 70.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6803201, p. 161)"),
        HouseholdMeasure("T229", "Crua, parte comestível", "Fatia", "fatia", 22.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6803201, p. 161)"),
        HouseholdMeasure("T239", "Cru", "Morango unidade média", "unidade média", 12.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6805201, p. 169)"),
        HouseholdMeasure("T239", "Cru", "Morango unidade pequena", "unidade pequena", 7.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6805201, p. 169)"),
        HouseholdMeasure("T239", "Cru", "Xícara de chá", "xícara de chá (10 unid.)", 120.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6805201, p. 169)"),
        HouseholdMeasure("T256", "Crua", "Bago / unidade média", "unidade / bago", 8.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6803901, p. 164)"),
        HouseholdMeasure("T256", "Crua", "Unidade pequena", "unidade pequena", 4.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6803901, p. 164)"),
        HouseholdMeasure("T256", "Crua", "Cacho pequeno", "cacho pequeno", 170.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6803901, p. 164)"),
        HouseholdMeasure("T260", "Extra virgem, massa incorporada", "Colher de sopa", "colher de sopa", 8.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8400101, p. 473)"),
        HouseholdMeasure("T260", "Extra virgem, massa incorporada", "Colher de sobremesa", "colher de sobremesa", 5.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8400101, p. 473)"),
        HouseholdMeasure("T260", "Extra virgem, massa incorporada", "Colher de chá", "colher de chá", 2.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8400101, p. 473)"),
        HouseholdMeasure("T260", "Extra virgem, massa incorporada", "Colher de café", "colher de café", 1.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8400101, p. 473)"),
        HouseholdMeasure("T261", "Pronta, massa incorporada", "Ponta de faca", "ponta de faca", 5.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7901501, p. 376)"),
        HouseholdMeasure("T261", "Pronta, massa incorporada", "Colher de café", "colher de café", 4.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7901501, p. 375)"),
        HouseholdMeasure("T261", "Pronta, massa incorporada", "Colher de chá", "colher de chá", 8.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7901501, p. 375)"),
        HouseholdMeasure("T261", "Pronta, massa incorporada", "Colher de sobremesa", "colher de sobremesa", 23.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7901501, p. 375)"),
        HouseholdMeasure("T261", "Pronta, massa incorporada", "Colher de sopa", "colher de sopa", 32.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7901501, p. 375)"),
        HouseholdMeasure("T272", "Pronto, massa incorporada", "Colher de sopa", "colher de sopa", 8.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8400301, p. 474)"),
        HouseholdMeasure("T272", "Pronto, massa incorporada", "Colher de chá", "colher de chá", 2.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8400301, p. 474)"),
        HouseholdMeasure("T272", "Pronto, massa incorporada", "Colher de café", "colher de café", 1.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8400301, p. 474)"),
        HouseholdMeasure("T326", "Moído e cozido, pesado pronto", "Colher de sopa", "colher de sopa", 25.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7104301, p. 259)"),
        HouseholdMeasure("T326", "Moído e cozido, pesado pronto", "Colher de sobremesa", "colher de sobremesa", 12.5, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7104301, p. 259)"),
        HouseholdMeasure("T326", "Moído e cozido, pesado pronto", "Colher de arroz/servir", "colher de arroz / escumadeira", 60.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7104301, p. 259)"),
        HouseholdMeasure("T326", "Moído e cozido, pesado pronto", "Concha", "concha", 120.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7104301, p. 259)"),
        HouseholdMeasure("T377", "Grelhado, pesado pronto", "Bife médio", "bife médio", 100.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7100501, p. 229)"),
        HouseholdMeasure("T377", "Grelhado, pesado pronto", "Pedaço médio", "pedaço / fatia", 35.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7100501, p. 229)"),
        HouseholdMeasure("T401", "Empanado pronto", "Filé médio", "filé médio", 140.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7800402, p. 344)"),
        HouseholdMeasure("T401", "Empanado pronto", "Porção (Guia Alimentar)", "porção", 80.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7800402, p. 344)"),
        HouseholdMeasure("T448", "Pronto para consumo", "Pote (unidade)", "pote", 200.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7901204, p. 374)"),
        HouseholdMeasure("T448", "Pronto para consumo", "Copo americano", "copo americano", 150.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7901204, p. 373)"),
        HouseholdMeasure("T448", "Pronto para consumo", "Copo médio", "copo médio", 240.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7901204, p. 373)"),
        HouseholdMeasure("T448", "Pronto para consumo", "Colher de sopa", "colher de sopa", 15.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7901204, p. 373)"),
        HouseholdMeasure("T453", "Pronto para consumo", "Colher de sopa", "colher de sopa", 15.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7900901, p. 371)"),
        HouseholdMeasure("T453", "Pronto para consumo", "Colher de sobremesa", "colher de sobremesa", 10.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7900901, p. 371)"),
        HouseholdMeasure("T453", "Pronto para consumo", "Colher de chá", "colher de chá", 2.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7900901, p. 371)"),
        HouseholdMeasure("T453", "Pronto para consumo", "Lata", "lata", 395.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7900901, p. 371)"),
        HouseholdMeasure("T461", "Pronto para consumo", "Fatia média", "fatia média", 45.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7902001, p. 378)"),
        HouseholdMeasure("T461", "Pronto para consumo", "Porção (Guia Alimentar)", "porção", 50.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7902001, p. 378)"),
        HouseholdMeasure("T468", "Pronto para consumo", "Colher de sopa", "colher de sopa", 30.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7902901, p. 381)"),
        HouseholdMeasure("T468", "Pronto para consumo", "Colher de sobremesa", "colher de sobremesa", 15.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7902901, p. 381)"),
        HouseholdMeasure("T468", "Pronto para consumo", "Colher de chá", "colher de chá", 7.5, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7902901, p. 381)"),
        HouseholdMeasure("T468", "Pronto para consumo", "Colher de café", "colher de café", 3.8, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7902901, p. 381)"),
        HouseholdMeasure("T468", "Pronto para consumo", "Ponta de faca", "ponta de faca", 6.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7902901, p. 381)"),
        HouseholdMeasure("T475", "Infusão pronta a 5%, coada", "Xícara de chá", "xícara de chá", 200.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8206301, p. 458)"),
        HouseholdMeasure("T475", "Infusão pronta a 5%, coada", "Copo americano", "copo americano", 150.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8206301, p. 458)"),
        HouseholdMeasure("T475", "Infusão pronta a 5%, coada", "Copo médio", "copo médio", 240.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8206301, p. 458)"),
        HouseholdMeasure("T475", "Infusão pronta a 5%, coada", "Copo grande", "copo grande / caneca", 300.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8206301, p. 458)"),
        HouseholdMeasure("T488", "Inteiro sem casca, cozido por 10 minutos", "Unidade média", "unidade média", 45.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7803301, p. 362)"),
        HouseholdMeasure("T488", "Inteiro sem casca, cozido por 10 minutos", "Metade de unidade", "metade", 22.5, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7803301, p. 361)"),
        HouseholdMeasure("T488", "Inteiro sem casca, cozido por 10 minutos", "Porção (Guia Alimentar)", "porção (2 unidades)", 90.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7803301, p. 362)"),
        HouseholdMeasure("T491", "Pó, antes da diluição", "Colher de sopa", "colher de sopa", 16.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6900821, p. 181)"),
        HouseholdMeasure("T491", "Pó, antes da diluição", "Colher de sobremesa", "colher de sobremesa", 11.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6900821, p. 181)"),
        HouseholdMeasure("T491", "Pó, antes da diluição", "Colher de chá", "colher de chá", 4.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6900821, p. 181)"),
        HouseholdMeasure("T491", "Pó, antes da diluição", "Colher de café", "colher de café", 2.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6900821, p. 181)"),
        HouseholdMeasure("T492", "Seco, massa incorporada", "Colher de sopa", "colher de sopa", 24.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6906602, p. 205)"),
        HouseholdMeasure("T492", "Seco, massa incorporada", "Colher de sobremesa", "colher de sobremesa", 16.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6906602, p. 205)"),
        HouseholdMeasure("T492", "Seco, massa incorporada", "Colher de chá", "colher de chá", 5.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6906602, p. 205)"),
        HouseholdMeasure("T492", "Seco, massa incorporada", "Colher de café", "colher de café", 2.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6906602, p. 205)"),
        HouseholdMeasure("T524", "Com ovos, pronta", "Colher de sopa", "colher de sopa", 27.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7004301, p. 216)"),
        HouseholdMeasure("T524", "Com ovos, pronta", "Colher de sobremesa", "colher de sobremesa", 17.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7004301, p. 216)"),
        HouseholdMeasure("T524", "Com ovos, pronta", "Colher de chá", "colher de chá", 6.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7004301, p. 216)"),
        HouseholdMeasure("T524", "Com ovos, pronta", "Sachê", "sachê", 8.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7004301, p. 216)"),
        HouseholdMeasure("T524", "Com ovos, pronta", "Ponta de faca", "ponta de faca", 4.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7004301, p. 216)"),
        HouseholdMeasure("T533", "Cozido com sal, pesado pronto", "Fatia / pedaço médio", "fatia / pedaço médio", 135.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6902901, p. 192)"),
        HouseholdMeasure("T533", "Cozido com sal, pesado pronto", "Metade de pedaço médio", "metade", 67.5, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6902901, p. 193)"),
        HouseholdMeasure("T561", "Cozido em água", "Concha média", "concha média", 140.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6303102, p. 43)"),
        HouseholdMeasure("T561", "Cozido em água", "Colher de arroz/servir", "colher de arroz", 35.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6303102, p. 43)"),
        HouseholdMeasure("T561", "Cozido em água", "Colher de sopa", "colher de sopa", 17.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6303102, p. 43)"),
        HouseholdMeasure("T561", "Cozido em água", "Colher de sobremesa", "colher de sobremesa", 8.5, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6303102, p. 43)"),
        HouseholdMeasure("T561", "Cozido em água", "Colher de chá", "colher de chá", 4.3, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6303102, p. 43)"),
        HouseholdMeasure("T561", "Cozido em água", "Porção (Guia Alimentar)", "porção (grãos)", 50.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 6303102, p. 43)"),
        HouseholdMeasure("U172217", "Leite fluido, integral", "Copo médio", "copo médio", 240.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7900101, p. 367)"),
        HouseholdMeasure("U172217", "Leite fluido, integral", "Copo americano", "copo americano", 150.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7900101, p. 367)"),
        HouseholdMeasure("U172217", "Leite fluido, integral", "Xícara de chá", "xícara de chá", 200.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7900101, p. 368)"),
        HouseholdMeasure("U172217", "Leite fluido, integral", "Copo grande", "copo grande / caneca", 300.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7900101, p. 367)"),
        HouseholdMeasure("U171477", "Carne assada, sem pele", "Filé médio", "filé médio", 100.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7800401, p. 340)"),
        HouseholdMeasure("U171477", "Carne assada, sem pele", "Peito médio", "peito médio", 180.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7800401, p. 340)"),
        HouseholdMeasure("U172796", "Pronto para consumo", "Pão de hambúrguer unidade", "unidade", 70.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8000103, p. 392)"),
        HouseholdMeasure("U172796", "Pronto para consumo", "Metade de unidade", "metade", 35.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8000103, p. 392)"),
        HouseholdMeasure("U175177", "Peixe preparado com calor seco", "Filé médio", "filé médio", 120.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7400101, p. 303)"),
        HouseholdMeasure("U175177", "Peixe preparado com calor seco", "Posta média", "posta média", 200.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7400101, p. 303)"),
        HouseholdMeasure("U175177", "Peixe preparado com calor seco", "Posta pequena", "posta pequena", 150.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 7400101, p. 303)"),
        HouseholdMeasure("U173232", "Chá de ervas pronto e sem açúcar", "Xícara de chá", "xícara de chá", 200.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8206301, p. 458)"),
        HouseholdMeasure("U173232", "Chá de ervas pronto e sem açúcar", "Copo americano", "copo americano", 150.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8206301, p. 458)"),
        HouseholdMeasure("U173232", "Chá de ervas pronto e sem açúcar", "Copo médio", "copo médio", 240.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8206301, p. 458)"),
        HouseholdMeasure("U173232", "Chá de ervas pronto e sem açúcar", "Copo grande", "copo grande / caneca", 300.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8206301, p. 458)"),
        HouseholdMeasure("U174156", "Pronta e sem açúcar", "Xícara de chá", "xícara de chá", 200.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8206301, p. 458)"),
        HouseholdMeasure("U174156", "Pronta e sem açúcar", "Copo americano", "copo americano", 150.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8206301, p. 458)"),
        HouseholdMeasure("U174156", "Pronta e sem açúcar", "Copo médio", "copo médio", 240.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8206301, p. 458)"),
        HouseholdMeasure("U174156", "Pronta e sem açúcar", "Copo grande", "copo grande / caneca", 300.0, "IBGE POF 2008-2009, Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil, 2011 (cód. 8206301, p. 458)"),
        HouseholdMeasure("U173647", "Água de beber", "Copo (8 fl oz / ~237 mL)", "copo (237 mL)", 237.0, "USDA FoodData Central SR Legacy, FDC 173647, 2018 (água potável não consta na IBGE POF)"),
        HouseholdMeasure("U173647", "Água de beber", "Litro (1000 mL)", "litro", 1000.0, "USDA FoodData Central SR Legacy, FDC 173647, 2018 (água potável não consta na IBGE POF)")
    )

    private val byFoodId: Map<String, List<HouseholdMeasure>> = all.groupBy(HouseholdMeasure::foodId)

    fun forFood(foodId: String): List<HouseholdMeasure> = byFoodId[foodId].orEmpty()

    fun find(foodId: String, unitOrUtensil: String): HouseholdMeasure? {
        val query = unitOrUtensil.trim()
        if (query.isEmpty()) return null
        return forFood(foodId).firstOrNull {
            it.unitLabel.equals(query, ignoreCase = true) || it.utensil.equals(query, ignoreCase = true)
        }
    }

    fun convert(foodId: String, unitOrUtensil: String, quantity: Double): Double? {
        require(quantity.isFinite() && quantity >= 0.0)
        val match = find(foodId, unitOrUtensil) ?: return null
        return Nutrition.convert(quantity, match.unitLabel, match.gramsPerUnit)
    }
}
