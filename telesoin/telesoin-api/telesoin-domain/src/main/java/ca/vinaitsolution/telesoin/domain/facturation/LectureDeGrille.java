package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * La lecture d'une grille tarifaire en CSV (critère 9.1, ADR-0067 complété, US-469) : un en-tête
 * {@code reference;service;unite;prix;du;au} (séparateur « ; » ou « , »), puis une ligne par tarif — la référence de
 * l'entente, le code (ou code externe) du service, HEURE ou VISITE, le prix en dollars, la période. Chaque ligne fautive
 * est refusée seule, avec son numéro et ce qu'il faut corriger; rien n'est écrit ici.
 */
public final class LectureDeGrille {

    static final List<String> COLONNES = List.of("reference", "service", "unite", "prix", "du", "au");

    /** Une entente du prestataire : son identifiant et les services qu'elle couvre. */
    public record EntenteConnue(UUID identifiant, Set<IdentifiantValeur> services) {
    }

    /** Une ligne acceptée : son numéro, l'entente, le service, l'unité, le prix en cents et la période. */
    public record LigneLue(int ligne, UUID entente, IdentifiantValeur service, UniteDeTarif unite, long prixEnCents,
                           LocalDate du, Optional<LocalDate> au) {
    }

    /** Une ligne refusée, et pourquoi. */
    public record Refus(int ligne, String motif) {
    }

    /** Ce que la grille dit : les lignes acceptées, les refusées. */
    public record Lecture(List<LigneLue> lignes, List<Refus> refus) {

        public Lecture {
            lignes = List.copyOf(lignes);
            refus = List.copyOf(refus);
        }

        public boolean estApplicable() {
            return refus.isEmpty() && !lignes.isEmpty();
        }
    }

    private LectureDeGrille() {
    }

    /** La grille lue contre les ententes du prestataire (par référence) et les services (par code). */
    public static Lecture lire(String contenu, Map<String, EntenteConnue> ententes,
                               Map<String, IdentifiantValeur> services) {
        List<String> lignes = contenu == null ? List.of() : contenu.strip().lines().toList();
        if (lignes.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.facturation.grille-vide-tete-puis-ligne-tarif-attendus",
                    "La grille est vide : un en-tête puis une ligne par tarif sont attendus.");
        }
        String separateur = lignes.getFirst().contains(";") ? ";" : ",";
        List<String> entete = List.of(lignes.getFirst().replace("﻿", "").toLowerCase(Locale.ROOT)
                .split(separateur, -1)).stream().map(String::strip).toList();
        if (!entete.equals(COLONNES)) {
            throw new RegleMetierViolee("L'en-tête de la grille doit être : " + String.join(separateur, COLONNES) + ".");
        }
        List<LigneLue> lues = new ArrayList<>();
        List<Refus> refus = new ArrayList<>();
        Set<String> vues = new HashSet<>();
        for (int rang = 1; rang < lignes.size(); rang++) {
            if (lignes.get(rang).isBlank()) {
                continue;
            }
            try {
                LigneLue lue = ligne(rang + 1, lignes.get(rang).split(separateur, -1), ententes, services);
                if (!vues.add(lue.entente() + "|" + lue.service() + "|" + lue.unite() + "|" + lue.du())) {
                    throw new RegleMetierViolee("refus.domaine.facturation.ligne-double-meme-entente-service-unite-debut",
                            "Ligne en double : même entente, service, unité et début.");
                }
                lues.add(lue);
            } catch (RegleMetierViolee fautive) {
                refus.add(new Refus(rang + 1, fautive.getMessage()));
            }
        }
        return new Lecture(lues, refus);
    }

    private static LigneLue ligne(int numero, String[] champs, Map<String, EntenteConnue> ententes,
                                  Map<String, IdentifiantValeur> services) {
        if (champs.length != COLONNES.size()) {
            throw new RegleMetierViolee("refus.domaine.facturation.six-colonnes-attendues",
                    "Six colonnes sont attendues.");
        }
        EntenteConnue entente = Optional.ofNullable(ententes.get(champs[0].strip())).orElseThrow(() ->
                new RegleMetierViolee("Entente « " + champs[0].strip() + " » inconnue pour ce prestataire."));
        IdentifiantValeur service = Optional.ofNullable(services.get(champs[1].strip())).orElseThrow(() ->
                new RegleMetierViolee("Service « " + champs[1].strip() + " » inconnu."));
        if (!entente.services().contains(service)) {
            throw new RegleMetierViolee("L'entente ne couvre pas le service « " + champs[1].strip() + " ».");
        }
        UniteDeTarif unite = unite(champs[2]);
        long prix = prix(champs[3]);
        LocalDate du = date(champs[4], "début");
        Optional<LocalDate> au = champs[5].isBlank() ? Optional.empty() : Optional.of(date(champs[5], "fin"));
        if (au.filter(fin -> fin.isBefore(du)).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.facturation.fin-precede-debut", "La fin précède le début.");
        }
        return new LigneLue(numero, entente.identifiant(), service, unite, prix, du, au);
    }

    private static UniteDeTarif unite(String valeur) {
        try {
            return UniteDeTarif.valueOf(valeur.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException inconnue) {
            throw new RegleMetierViolee("Unité « " + valeur.strip() + " » : HEURE ou VISITE.");
        }
    }

    private static long prix(String valeur) {
        try {
            BigDecimal dollars = new BigDecimal(valeur.strip().replace(" ", "").replace(',', '.'));
            if (dollars.signum() <= 0 || dollars.scale() > 2) {
                throw new NumberFormatException();
            }
            return dollars.movePointRight(2).longValueExact();
        } catch (NumberFormatException | ArithmeticException illisible) {
            throw new RegleMetierViolee("Prix « " + valeur.strip() + " » : un montant positif, deux décimales au plus.");
        }
    }

    private static LocalDate date(String valeur, String quoi) {
        try {
            return LocalDate.parse(valeur.strip());
        } catch (DateTimeParseException illisible) {
            throw new RegleMetierViolee("Date de " + quoi + " « " + valeur.strip() + " » : AAAA-MM-JJ.");
        }
    }
}
