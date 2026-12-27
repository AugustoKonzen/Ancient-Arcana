# Ancient Arcana

Mod de magias para **Minecraft 1.20.1 / Forge 47.4.32 / Java 17**. A especificação está em `.claude/ancient_magic_mod_context_v2.md`.

## Comandos (PowerShell)

| Comando | O que faz |
|---|---|
| `.\gradlew runClient` | Abre o jogo com o mod |
| `.\gradlew build` | Gera `build/libs/ancientarcana-1.0.0.jar` (é este que vai na pasta `mods`; o `-unobfuscated` não) |
| `.\gradlew runGameTestServer` | Roda os testes dentro do jogo |

O Gradle baixa o JDK 17 sozinho se ele não estiver instalado.

## Onde fica cada coisa

| Pasta (`src/main/java/com/ancientarcana`) | Conteúdo |
|---|---|
| `spell` | Uma classe por feitiço; `Spells.java` é o catálogo |
| `magic` | Mana, conjuração, cooldowns, aprendizado e atributos |
| `config` | Todos os números de balanceamento |
| `registry`, `item`, `block`, `entity`, `effect`, `enchantment` | Conteúdo registrado no jogo |
| `worldgen` | Ancient Mage Tower, Elemental Temple, Ruined Sanctuary, Forgotten Crypt e Arcane Citadel |
| `beyond` | The Arcane Beyond: ritual da Convergence (`ConvergenceStructure`), portais persistentes (`RiftData`), travessia (`RiftTravel`) e blocos; `beyond/worldgen` tem o terreno das ilhas e as features |
| `elemental` | Os cinco elementos do templo e o que cada um faz |
| `event`, `network`, `client` | Eventos, pacotes, telas, HUD e renderização |
| `gametest` | Testes automatizados |

## Balanceamento

Os valores ficam em `saves/<mundo>/serverconfig/ancientarcana-server.toml` (ou `world/serverconfig` em servidores) e são
sincronizados com os clientes. O grimório e as telas leem os mesmos valores.

## The Arcane Beyond

A dimensão `ancientarcana:arcane_beyond` é aberta pela Arcane Convergence, explicada no último capítulo do grimoire. Ele aparece depois de o jogador ter segurado os três Cores, ou de ver um ritual ser concluído (no criativo, sempre). O botão "Mostrar no mundo" projeta a estrutura e acompanha a construção.

O ritual usa um altar circular de 11x11 (`ConvergenceStructure.CIRCLE`, a mesma definição para o ritual, a projeção e as plantas do grimoire): um Core em cada pedestal, um Arcane Catalyst no altar e, agachado com a mão vazia, um toque no altar. Leva 12 segundos, e os quatro itens só são consumidos quando a fenda se abre. Portais feitos com a antiga moldura (`ConvergenceStructure.FRAME`) continuam funcionando: os salvos sem o campo `Shape` são lidos assim, e construir o círculo em volta do mesmo altar os converte sem novo custo. O círculo pode estar virado para qualquer lado, e os Cores podem ficar em qualquer ordem. Quebrar o altar encerra o portal dos dois lados; quebrar outro bloco só fecha a fenda. O lado do Beyond ainda usa a moldura. Enquanto a fenda puxa um jogador, `RiftTravel` avisa o cliente dele (`RiftPacket`), e `RiftSight` desenha e toca o efeito da travessia.

- Biomas, minérios e árvores: `data/ancientarcana/worldgen`. A forma dos continentes fica em `IslandTerrain`.
- Para visitar sem o ritual: `/execute in ancientarcana:arcane_beyond run tp @s 0 200 0` (voando).
- `BeyondTerrainTests` mede o terreno em 6 seeds e escreve os números no log, em linhas que começam com `BEYOND`.

## Arcane Citadel

A dungeon final (`ancientarcana:arcane_citadel`) só existe no Beyond, em chunks novos. `CitadelLayout` é a planta, `CitadelStructure` escolhe o lugar e `CitadelPiece` constrói. `CitadelData` guarda cada encontro: The First Arcanist aparece uma vez por Citadel e, depois de morto, volta com uma Arcanist Offering usada no Throne of Convergence, passados 60 segundos.

- Os ataques do boss estão em `entity/FirstArcanist`; a onda e o pulso supremos, usados também pelo jogador, em `magic/SupremeArts`.
- Arcanium, Aetherium e Transcendent Armor: `item/armor/ArcaneArmorItem`. Redução de dano, Ward, voo e penetração de armadura: `event/EndgameEvents`.
- `/summon ancientarcana:the_first_arcanist` cria um boss sem ligação com nenhum trono.
- `CitadelTerrainTests` escreve no log a frequência em 6 seeds (`CITADEL`), e `ArcanistTests` a pressão do boss comparada com a do Warden e dos outros bosses (`PRESSURE`).
- A durabilidade das armaduras do Beyond fica em `ArcaneArmorItem.Tier`, como múltiplo da netherite (Arcanium 5, Aetherium 12). `ArmorWearTests` escreve no log o desgaste por minuto contra o boss (`WEAR`).

## Quick Cast

Três slots por personagem (`PlayerMagic.quick`), associados no menu de feitiços e guardados pelo ID do feitiço; as teclas são do Controls (`ClientSetup.QUICK_CAST`). Os dois caminhos usam o mesmo `SpellEngine.beginCast`: o cliente só diz qual entrada foi apertada (`CastPacket`), e o servidor resolve o feitiço. Uma canalização só termina com a tecla que a começou.

## Adicionar um feitiço

1. Crie uma classe que estenda `Spell` (use `FireballSpell` como modelo).
2. Registre-a em `Spells.bootstrap()`.
3. Adicione `spell.ancientarcana.<nome>` e `.desc` em `assets/ancientarcana/lang` e o ícone 32x32 em `textures/spell/<nome>.png`.

Config, árvore de habilidades, menu e grimório são gerados a partir da definição.

## Comandos de operador

`/ancientarcana learnall | learncommon | learnunorthodox | reset | refill | maxmana <valor>` e `/locate structure ancientarcana:ancient_mage_tower`, `ancientarcana:elemental_temple`, `ancientarcana:ruined_sanctuary` ou `ancientarcana:forgotten_crypt`. Dentro do Beyond: `/locate structure ancientarcana:arcane_citadel`
