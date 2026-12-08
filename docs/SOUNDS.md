# Letter sounds

For every letter or phrase, the app plays the first source it finds:

1. **A parent's recording**, made in the app under Settings → «Записати свій голос».
   It is stored in app-private storage at `files/recordings/<alphabet>/<key>.m4a`.
2. **A bundled file** at `app/src/main/assets/sounds/<alphabet>/<key>.<ext>`.
   Supported extensions are `mp3`, `ogg`, `m4a`, and `wav`.
3. **Android text-to-speech** in the alphabet's language. This needs a Ukrainian voice,
   for example from Google Speech Services.

## Adding bundled recordings

Name each file after the key in the table below. For example, put
`app/src/main/assets/sounds/uk/be.mp3` in the assets folder and rebuild.
Keep the clips short, with no silence at the start.

| Key | Letter | Spoken name |
|-----|--------|-------------|
| `a` | А а | а |
| `be` | Б б | бе |
| `ve` | В в | ве |
| `he` | Г г | ге |
| `ghe` | Ґ ґ | ґе |
| `de` | Д д | де |
| `e` | Е е | е |
| `ye` | Є є | є |
| `zhe` | Ж ж | же |
| `ze` | З з | зе |
| `y` | И и | и |
| `i` | І і | і |
| `yi` | Ї ї | ї |
| `yot` | Й й | йот |
| `ka` | К к | ка |
| `el` | Л л | ел |
| `em` | М м | ем |
| `en` | Н н | ен |
| `o` | О о | о |
| `pe` | П п | пе |
| `er` | Р р | ер |
| `es` | С с | ес |
| `te` | Т т | те |
| `u` | У у | у |
| `ef` | Ф ф | еф |
| `kha` | Х х | ха |
| `tse` | Ц ц | це |
| `che` | Ч ч | че |
| `sha` | Ш ш | ша |
| `shcha` | Щ щ | ща |
| `soft_sign` | Ь ь | м'який знак |
| `yu` | Ю ю | ю |
| `ya` | Я я | я |
| `phrase_praise` | — | «Молодець!» (played after a correct answer) |
| `phrase_try_again` | — | «Спробуй ще раз» (played after a wrong answer) |

Words use the key `word_<id>`, for example `word_kit.mp3` for «кіт».
The word list with ids is in `app/src/main/java/com/example/readingteacher/alphabet/UkrainianAlphabet.kt`.

## Generating the files with open-source text-to-speech

To ship one consistent voice without recording it yourself, you can generate the files on a
computer with [Piper](https://github.com/rhasspy/piper). Piper is open source and has
Ukrainian voices, such as `uk_UA-ukrainian_tts-medium`. Check the license of the voice
you choose before you publish the app.

```sh
echo "бе" | piper --model uk_UA-ukrainian_tts-medium.onnx --output_file be.wav
```

## Adding a language

Create another `Alphabet` (see `alphabet/UkrainianAlphabet.kt` or `alphabet/EnglishAlphabet.kt`) and register it in `Alphabets.all`.
Then put its sounds in `assets/sounds/<its id>/`.

English is already included: its sound files go in `assets/sounds/en/`, with keys from
`alphabet/EnglishAlphabet.kt` (letters `a`…`z`, words `word_cat`, `word_dog` and so on). To translate the UI, add `res/values-xx/strings.xml` for the alphabet's locale: the app shows the language of the chosen alphabet.
