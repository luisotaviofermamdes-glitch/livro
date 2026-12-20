# GojoEnchant 1.1.0

Plugin Paper para Minecraft 26.3 (Java 25). Utiliza encantamentos vanilla, sem criar encantamentos personalizados. Inclui uma Mesa Arcana e um Livro Arcano fabricáveis; o resultado é um livro encantado vanilla.

## Mesa Arcana

A Mesa Arcana é uma mesa especial de encantamentos, com um grimório roxo, ícones de livros e páginas navegáveis. A mesa comum do Minecraft permanece separada.

### Craft da Mesa Arcana

| | | |
|---|---|---|
| Lápis-lazúli | Diamante | Lápis-lazúli |
| Obsidiana | Mesa de encantamentos | Obsidiana |
| Obsidiana | Obsidiana | Obsidiana |

### Craft do Livro Arcano

| | | |
|---|---|---|
| Vazio | Lápis-lazúli | Vazio |
| Papel | Livro comum | Papel |
| Vazio | Lápis-lazúli | Vazio |

Coloque a Mesa Arcana, fabrique um Livro Arcano e clique na mesa. Escolha um encantamento no grimório. A mesa consome um Livro Arcano e 5 níveis de XP por padrão e devolve um livro encantado vanilla. Não requer OP. O custo é configurável em `magic-table.xp-cost`, e o nível em `enchanting-table-level`.

## Comandos (OP por padrão)

- `/gojoenchant all 255` — aplica todos os encantamentos vanilla ao item na mão.
- `/gojoenchant sharpness 100` — aplica Afiação nível 100.
- `/gojoenchant minecraft:efficiency 255` — aplica Eficiência nível 255.
- `/gojoenchant list` — lista as chaves dos encantamentos vanilla.
- `/gojoenchant reload` — recarrega a configuração, inclusive pelo console.

Segure um livro comum (somente uma unidade) ou livro encantado para aplicar encantamentos armazenados.

## Configuração

- `max-level`: máximo solicitado, limitado a 255 pelo formato de dados vanilla. O valor legado 1000 é aceito como configuração, mas o máximo efetivo é 255. Valores maiores não produzem encantamentos vanilla reais de nível 1000; alguns efeitos também possuem limites próprios.
- `enchanting-table-level`: nível dos encantamentos vanilla sorteados pela mesa, limitado pelo máximo efetivo.
- `allow-incompatible`: permite combinar encantamentos conflitantes na bigorna, respeitando o tipo do item. Os comandos administrativos permitem encantamentos forçados.
- `apply-to-enchanted-books`: ativa o suporte a livros pelos comandos, mesa e resultados personalizados de bigorna.
- `custom-anvil-cost`: custo em níveis das combinações personalizadas quando a bigorna vanilla rejeita um livro (1–39).

A bigorna soma um nível quando dois encantamentos possuem níveis iguais; quando são diferentes, conserva o maior, respeitando o limite. Reparos vanilla continuam usando suas regras normais.

## Compilar

Com Java 25 e Gradle compatível, execute `gradle clean build`. O GitHub Actions também executa os testes e gera o JAR em `build/libs/`.

Permissão dos comandos: `gojoenchant.admin`.
