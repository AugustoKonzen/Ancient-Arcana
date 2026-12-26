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
| `worldgen` | Ancient Mage Tower, Elemental Temple, Ruined Sanctuary e Forgotten Crypt |
| `elemental` | Os cinco elementos do templo e o que cada um faz |
| `event`, `network`, `client` | Eventos, pacotes, telas, HUD e renderização |
| `gametest` | Testes automatizados |

## Balanceamento

Os valores ficam em `saves/<mundo>/serverconfig/ancientarcana-server.toml` (ou `world/serverconfig` em servidores) e são
sincronizados com os clientes. O grimório e as telas leem os mesmos valores.

## Adicionar um feitiço

1. Crie uma classe que estenda `Spell` (use `FireballSpell` como modelo).
2. Registre-a em `Spells.bootstrap()`.
3. Adicione `spell.ancientarcana.<nome>` e `.desc` em `assets/ancientarcana/lang` e o ícone 32x32 em `textures/spell/<nome>.png`.

Config, árvore de habilidades, menu e grimório são gerados a partir da definição.

## Comandos de operador

`/ancientarcana learnall | learncommon | learnunorthodox | reset | refill | maxmana <valor>` e `/locate structure ancientarcana:ancient_mage_tower`, `ancientarcana:elemental_temple`, `ancientarcana:ruined_sanctuary` ou `ancientarcana:forgotten_crypt`
