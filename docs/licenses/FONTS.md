# Bundled fonts

ClipFlow bundles four typefaces so the font setting works offline and needs no internet permission.
All are published on Google Fonts under the **SIL Open Font License 1.1** (https://openfontlicense.org), which allows
free use, embedding and redistribution in apps, including commercial ones, provided the fonts are not sold on their own
and the licence is kept with them.

| Font | Source (google/fonts repository) | File in app |
|---|---|---|
| Inter | `ofl/inter` | `res/font/font_inter.ttf` |
| Nunito | `ofl/nunito` | `res/font/font_nunito.ttf` |
| Montserrat | `ofl/montserrat` | `res/font/font_montserrat.ttf` |
| Open Sans | `ofl/opensans` | `res/font/font_opensans.ttf` |

The fifth option, **System**, is the device's own default font.

Before release: copy each family's `OFL.txt` (found beside the font in the google/fonts repository) into this folder and
credit the fonts in the store listing or About screen if you wish (attribution is not required by the OFL).
Fonts do not contain Indian-script glyphs for all of these families, so Hindi, Telugu, Kannada, Tamil and Malayalam text
falls back to the system font automatically.
