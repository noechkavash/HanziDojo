# data/

The large generated and downloaded data files (about 248 MB) are not included in this repository.
They are rebuilt by the scripts in `../tools/` from the sources listed in `../THIRD_PARTY_NOTICES.md`
(Make Me a Hanzi, CC-CEDICT, Wiktionary via kaikki.org, Tatoeba, SUBTLEX-CH and the HSK word lists).

The finished app database is bundled at
`core/src/commonMain/composeResources/files/hanzi-dojo-data-v101.sqlite`, so the app builds without anything here.
