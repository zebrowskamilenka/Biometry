# Biometry — Weryfikacja tożsamości na podstawie raportów EKG

Aplikacja na system Android działająca w trybie offline, realizująca biometryczną weryfikację użytkownika na podstawie raportów EKG z urządzeń Huawei Health (np. Huawei Watch D2). Projekt łączy warstwę mobilną w języku Java (`MeasurementActivity`, `ResultActivity`, `PdfRead`, `EcgTemplateView`) z silnikiem przetwarzania sygnałów i dopasowania w języku Python uruchamianym lokalnie przez Chaquopy (`ecg_engine.py`).

## Architektura i potok przetwarzania sygnału

1. **Renderowanie raportu:** Strona raportu PDF jest renderowana przez `PdfRenderer` do obrazu rastrowego i przekazywana do modułu `ecg_engine.py`.
2. **Izolacja krzywej EKG:** Po przycięciu marginesów wyodrębniana jest maska czerwonych pikseli wykresu (`redness > 30` oraz kanał czerwony `> 110`), co oddziela przebieg od siatki i tekstu.
3. **Detekcja pasków i sygnał 1D:** Funkcja `_detect_ecg_strips` wyznacza poziome pasy wykresu na podstawie liczby czerwonych pikseli w wierszach. W każdym paśmie `_extract_beats_from_roi` wyznacza medianę współrzędnej pionowej w kolumnach i uzupełnia braki interpolacją liniową.
4. **Detekcja załamków R:** Algorytm `_pan_tompkins_r_peaks` filtruje sygnał pasmowo, wyznacza pochodną, podnosi ją do kwadratu, całkuje w oknie ruchomym oraz znajduje szczyty załamków R z progiem adaptacyjnym i okresem refrakcji.
5. **Segmentacja i normalizacja uderzeń:** Na podstawie mediany odstępów R-R wycinane są pojedyncze ewolucje (`0.28 * median_rr` przed R oraz `0.52 * median_rr` po R), próbkowane liniowo do **150 próbek** i standaryzowane metodą Z-score (zerowa średnia, jednostkowe odchylenie standardowe).

## Tworzenie wzorca sygnału (`process_reference`)

Wzorzec biometryczny to pojedynczy, uśredniony i znormalizowany wektor 150 próbek opisujący charakterystyczny cykl pracy serca użytkownika:

- **Wstępna mediana:** Po wyodrębnieniu uderzeń (wymagane minimum 6 uderzeń) funkcja `process_reference` liczy medianę po wszystkich cyklach (`np.median(beats_arr, axis=0)`), uzyskując wstępny profil odniesienia odporny na pojedyncze wartości skrajne.
- **Selekcja czystych uderzeń:** Dla każdego uderzenia obliczana jest odległość `_beat_distance` względem mediany wstępnej. Odrzucane jest 30% najbardziej odstających cykli (powyżej 70. percentyla odległości), co usuwa uderzenia zniekształcone artefaktami.
- **Wzorzec końcowy i zapis:** Z zachowanych uderzeń wyznaczana jest mediana, poddawana ponownej normalizacji Z-score, pakowana do JSON-a (`template`) i zapisywana lokalnie w `SharedPreferences` (`BiometryPrefs`, klucz `ecg_template`). W `ResultActivity` wzorzec jest rysowany na ekranie w komponencie `EcgTemplateView`.

## Porównywanie sygnałów i decyzyjność (`verify_ecg`)

Podczas weryfikacji z badanego pliku wyodrębniane są pojedyncze uderzenia, a każde z nich jest porównywane z zapisanym wzorcem przez hybrydową funkcję `_beat_distance(template, beat)`:

| Składowa metryki | Zakres / metoda | Waga | Rola biometryczna |
| :--- | :--- | :---: | :--- |
| Sztywna różnica L1 na zespole QRS | Indeksy `45..59` bez rozciągania czasu | `0.35` | Zachowuje unikalną szerokość i kształt zespołu QRS; zapobiega dopasowaniu obcego serca przez warping |
| Ciasne DTW na fazie repolaryzacji | Indeksy `60..135`, `_dtw_tight` z `window=3` | `0.30` | Kompensuje drobne przesunięcia czasowe odcinka ST i załamka T przy zmiennym tętnie |
| Różnica nachyleń (pierwsza pochodna) | Średnia różnica `np.diff` całego cyklu | `0.20` | Porównuje dynamikę zboczy narastania i opadania fali |
| Odległość korelacji Pearsona | `1.0 - corr` na całym wektorze 150 próbek | `0.15` | Ocenia ogólne podobieństwo kształtu znormalizowanego przebiegu |

### Reguła decyzyjna i wizualizacja porównawcza

- **Agregacja po uderzeniach:** Z wektora odległości wszystkich uderzeń wyznaczany jest **30. percentyl (`best_30_dist`)** oraz **mediana (`median_dist`)**. Użycie 30. percentyla pozwala oprzeć decyzję na najbardziej stabilnych uderzeniach z 30-sekundowego zapisu, a kontrola mediany ogranicza wpływ silnie rozregulowanych pomiarów.
- **Próg akceptacji:** Warunek `match = True` wymaga spełnienia obu zależności: `best_30_dist < 0.15` oraz `median_dist < 0.25`.
- **Podgląd porównawczy:** Funkcja `verify_ecg` wyznacza dodatkowo znormalizowaną medianę uderzeń z badanego pliku (`probe_template`) wyłącznie do celów wizualnych. W `ResultActivity` komponent `EcgTemplateView` nakłada oba przebiegi w dwóch kolorach, umożliwiając wzrokową ocenę zgodności wzorca z sygnałem weryfikowanym.

## Podsumowanie wniosków projektowych

- Wyodrębnianie sygnału bezpośrednio z rastrowanego raportu PDF pozwala działać w pełni offline bez zewnętrznego API, ale wymaga stabilnej segmentacji pasków i odporności na szumy pomiarowe.
- Połączenie sztywnego porównania zespołu QRS z ograniczonym oknem DTW na fazie repolaryzacji oraz cechami pochodnych zwiększa rozróżnialność między osobami w porównaniu do prostego dopasowania kształtu.
- Dobór progu decyzyjnego (`0.15` dla `best_30_dist`) stanowi kompromis między odrzucaniem prób obcych osób a akceptacją własnych nagrań o zmiennej jakości.
