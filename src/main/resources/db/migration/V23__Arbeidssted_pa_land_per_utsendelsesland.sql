-- MELOSYS-8389: Arbeidssted på land oppgis per utsendelsesland.
-- paLand.fastEllerVekslendeArbeidssted og paLand.fastArbeidssted flyttes til paLand.arbeidssteder[0],
-- med landet fra utsendingsperiodeOgLand. utsendelseLand lagres som liste.
-- Mangler landet, blir arbeidssteder tom, og arbeidsstedet må oppgis på nytt.

UPDATE skjema
SET data = jsonb_set(
    data,
    '{arbeidsstedIUtlandet,paLand}',
    ((data #> '{arbeidsstedIUtlandet,paLand}') - 'fastEllerVekslendeArbeidssted' - 'fastArbeidssted')
        || jsonb_build_object(
            'arbeidssteder',
            CASE
                WHEN jsonb_typeof(data #> '{utsendingsperiodeOgLand,utsendelseLand}') = 'string'
                    AND jsonb_typeof(data #> '{arbeidsstedIUtlandet,paLand,fastEllerVekslendeArbeidssted}') = 'string'
                THEN jsonb_build_array(jsonb_strip_nulls(jsonb_build_object(
                    'land', data #> '{utsendingsperiodeOgLand,utsendelseLand}',
                    'fastEllerVekslendeArbeidssted', data #> '{arbeidsstedIUtlandet,paLand,fastEllerVekslendeArbeidssted}',
                    'fastArbeidssted', data #> '{arbeidsstedIUtlandet,paLand,fastArbeidssted}'
                )))
                ELSE '[]'::jsonb
            END
        )
)
WHERE jsonb_typeof(data #> '{arbeidsstedIUtlandet,paLand}') = 'object'
  AND data #> '{arbeidsstedIUtlandet,paLand,arbeidssteder}' IS NULL;

UPDATE skjema
SET data = jsonb_set(
    data,
    '{arbeidsgiversData,arbeidsstedIUtlandet,paLand}',
    ((data #> '{arbeidsgiversData,arbeidsstedIUtlandet,paLand}') - 'fastEllerVekslendeArbeidssted' - 'fastArbeidssted')
        || jsonb_build_object(
            'arbeidssteder',
            CASE
                WHEN jsonb_typeof(data #> '{utsendingsperiodeOgLand,utsendelseLand}') = 'string'
                    AND jsonb_typeof(data #> '{arbeidsgiversData,arbeidsstedIUtlandet,paLand,fastEllerVekslendeArbeidssted}') = 'string'
                THEN jsonb_build_array(jsonb_strip_nulls(jsonb_build_object(
                    'land', data #> '{utsendingsperiodeOgLand,utsendelseLand}',
                    'fastEllerVekslendeArbeidssted', data #> '{arbeidsgiversData,arbeidsstedIUtlandet,paLand,fastEllerVekslendeArbeidssted}',
                    'fastArbeidssted', data #> '{arbeidsgiversData,arbeidsstedIUtlandet,paLand,fastArbeidssted}'
                )))
                ELSE '[]'::jsonb
            END
        )
)
WHERE jsonb_typeof(data #> '{arbeidsgiversData,arbeidsstedIUtlandet,paLand}') = 'object'
  AND data #> '{arbeidsgiversData,arbeidsstedIUtlandet,paLand,arbeidssteder}' IS NULL;

UPDATE skjema
SET data = jsonb_set(
    data,
    '{utsendingsperiodeOgLand,utsendelseLand}',
    jsonb_build_array(data #> '{utsendingsperiodeOgLand,utsendelseLand}')
)
WHERE jsonb_typeof(data #> '{utsendingsperiodeOgLand,utsendelseLand}') = 'string';
