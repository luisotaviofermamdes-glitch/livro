# GojoEnchant 1.5.2

Plugin Paper para Minecraft 26.3 (Java 25). Utiliza encantamentos vanilla, sem criar encantamentos personalizados. Inclui uma Mesa Arcana e um Livro Arcano fabricáveis; o resultado é um livro encantado vanilla.

Use `/receitasarcanas` para consultar os três crafts sem OP. Clique nos itens da última linha para trocar de receita. Fabrique os itens na bancada normal. A estante tem livros em relevo nos quatro lados, moldura de obsidiana e cristais de ametista.

## Mesa Arcana

A Mesa Arcana é uma mesa especial de encantamentos, com um grimório roxo, ícones de livros e páginas navegáveis. A mesa comum do Minecraft permanece separada. A Mesa Arcana tem modelo 3D próprio de obsidiana, detalhes dourados e quatro cristais de ametista, além de um grimório aberto separado que flutua e gira suavemente (uma volta a cada 6 segundos). Os dois modelos estão no pacote de recursos integrado. Mesas Arcanas anteriores são migradas automaticamente ao carregar o chunk; usamos uma estante talhada como suporte invisível ao modelo para evitar que o livro vanilla apareça junto. O craft e o menu continuam funcionando como antes.

### Craft da Mesa Arcana

As receitas são liberadas ao entrar no servidor. Para testar como OP, use `/gojoenchant mesa`.

| | | |
|---|---|---|
| Lápis-lazúli | Barra de netherita | Lápis-lazúli |
| Obsidiana | Mesa de encantamentos | Obsidiana |
| Obsidiana | Obsidiana | Obsidiana |

### Craft do Livro Arcano

| | | |
|---|---|---|
| Vazio | Lápis-lazúli | Vazio |
| Papel | Livro comum | Papel |
| Vazio | Lápis-lazúli | Vazio |

Coloque a Mesa Arcana, fabrique um Livro Arcano e clique na mesa. Escolha um encantamento no grimório. A mesa consome um Livro Arcano e 5 níveis de XP por padrão e devolve um livro encantado vanilla. Não requer OP. O custo é configurável em `magic-table.xp-cost`, e o nível em `enchanting-table-level`.

## Estante Arcana (modelo 3D)

| | | |
|---|---|---|
| Tábuas de carvalho escuro | Tábuas de carvalho escuro | Tábuas de carvalho escuro |
| Livro | Fragmento de ametista | Livro |
| Tábuas de carvalho escuro | Tábuas de carvalho escuro | Tábuas de carvalho escuro |

A Estante Arcana é exclusiva do plugin. Coloque-a no anel de dois blocos de distância da Mesa Arcana, no mesmo nível ou um bloco acima, deixando o espaço intermediário livre. Estantes comuns não contam. O menu exibe o número de estantes ativas e o nível resultante. A Mesa Arcana começa no nível 30 e recebe +15 por estante, até 15 estantes e o máximo de 255. A mesa vanilla e os comandos permanecem inalterados. Ajuste `magic-table.base-level`, `magic-table.level-per-shelf` e `magic-table.max-shelves` no config.

Os modelos 3D originais da estante, da mesa e do grimório estão incluídos no JAR como `GojoEnchant-Resources.zip`. O plugin extrai o ZIP em `plugins/GojoEnchant/` ao iniciar. Instale o ZIP nos resource packs dos clientes, ou hospede esse mesmo ZIP em HTTPS e coloque o URL direto em `resource-pack.url` para oferecê-lo no login. Sem o pacote, o modelo exclusivo pode aparecer como textura ausente. As texturas referenciam materiais vanilla; não substituímos nenhum bloco padrão globalmente.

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


### Comandos de administrador

Use `/livro 64` ou `/estante 15` dentro do jogo com OP ou `gojoenchant.admin`. Também aceitam `/livroarcano` e `/estantearcana`. A quantidade vai de 1 a 64 e, se omitida, vale 1.

### Quebra-Bedrock I
Segure uma picareta e clique na bedrock da Mesa Arcana com um Livro Arcano e o XP indicado. Administradores podem aplicar diretamente com `/quebrabedrock`. É um efeito do plugin marcado na picareta. Em sobrevivência, clique com o botão esquerdo na bedrock. O jogador e o bloco devem estar dentro da mesma região WorldGuard entre `mina`, `mina1` (VIP Esmeralda) e `mina2` (VIP Netherite) no mundo atual. A quebra respeita cancelamentos de proteção, gasta durabilidade e solta 1 bedrock por bloco, inclusive com Fortuna, salvo se outro plugin impedir o drop. Sem WorldGuard ou região válida, a quebra fica bloqueada. Para outro ID, ajuste `bedrock.region` em config.yml. Evite incluir o fundo do mundo na região.

Bedrock para venda. O plugin impede colocação, uso em molduras, dispensadores e receitas de bancada. Com EconomyShopGUI ativo, /sell sem argumentos abre /sellgui. Os preços são configurados no EconomyShopGUI e no Essentials. No console, testardropmina <mundo> cria e remove uma bedrock e seu drop em ar livre por região. Não simula permissões de jogador.
