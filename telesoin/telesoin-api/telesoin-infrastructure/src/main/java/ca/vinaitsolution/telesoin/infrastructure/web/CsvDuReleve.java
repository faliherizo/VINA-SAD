package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueAdresse;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueAffectation;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueRendezVous;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueTache;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueUsager;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Le relevé des horaires en CSV (critère 17.6; ADR-0230) : une ligne par rendez-vous, lisible par un tableur sans la
 * solution. UTF-8 avec marque d'ordre (Excel le reconnaît), point-virgule comme séparateur (le séparateur de liste
 * d'Excel en français canadien), fins de ligne CRLF et guillemets selon la RFC 4180. Les affectations et les tâches
 * d'un rendez-vous tiennent dans leur cellule, séparées par « | ».
 *
 * <p>Une cellule qui commence par =, +, - ou @ est préfixée d'une apostrophe : un tableur l'exécuterait sinon comme une
 * formule (injection CSV, OWASP).
 */
public final class CsvDuReleve {

    static final String MARQUE = "﻿";
    static final List<String> COLONNES = List.of("identifiant", "date", "debut", "fin", "duree_minutes", "statut",
            "equipe", "intervenants", "noms_intervenants", "usager_identifiant", "usager_nom", "usager_prenom",
            "adresse", "municipalite", "code_postal", "indications_d_acces", "lieu", "service_code", "service",
            "mode", "taches");
    private static final String SEPARATEUR = ";";
    private static final String LIGNE = "\r\n";
    private static final Pattern A_ENTOURER = Pattern.compile("[;\"\r\n]");
    private static final Pattern FORMULE = Pattern.compile("^[=+\\-@\t\r]");

    private CsvDuReleve() {
    }

    /** Le relevé entier, en-tête compris. */
    public static String ecrire(ReleveDesHoraires releve) {
        return MARQUE + Stream.concat(Stream.of(COLONNES), releve.rendezVous().stream().map(CsvDuReleve::cellules))
                .map(cellules -> cellules.stream().map(CsvDuReleve::cellule).collect(Collectors.joining(SEPARATEUR)))
                .collect(Collectors.joining(LIGNE, "", LIGNE));
    }

    private static List<String> cellules(VueRendezVous rendezVous) {
        Optional<VueUsager> usager = Optional.ofNullable(rendezVous.usager());
        Optional<VueAdresse> adresse = usager.map(VueUsager::adresse);
        return List.of(rendezVous.identifiant(), rendezVous.date(), rendezVous.debut(), rendezVous.fin(),
                String.valueOf(rendezVous.dureeMinutes()), rendezVous.statut(), rendezVous.equipe().libelle(),
                joindre(rendezVous.affectations(), VueAffectation::intervenant),
                joindre(rendezVous.affectations(), affectation -> texte(affectation.nom())),
                texte(usager.map(VueUsager::identifiant)), texte(usager.map(VueUsager::nom)),
                texte(usager.map(VueUsager::prenom)), texte(adresse.map(VueAdresse::enClair)),
                texte(adresse.map(VueAdresse::municipalite)), texte(adresse.map(VueAdresse::codePostal)),
                texte(adresse.map(VueAdresse::indications)), texte(rendezVous.lieu()), rendezVous.service().code(),
                texte(rendezVous.service().libelle()), texte(rendezVous.mode().libelle()),
                joindre(rendezVous.taches(), CsvDuReleve::tache));
    }

    private static String tache(VueTache tache) {
        return tache.libelle() + " (" + tache.etat() + ", échéance " + tache.echeance() + ")";
    }

    private static <T> String joindre(List<T> elements, Function<T, String> texte) {
        return elements.stream().map(texte).collect(Collectors.joining(" | "));
    }

    private static String texte(String valeur) {
        return valeur == null ? "" : valeur;
    }

    private static String texte(Optional<String> valeur) {
        return valeur.orElse("");
    }

    static String cellule(String valeur) {
        String neutre = FORMULE.matcher(valeur).find() ? "'" + valeur : valeur;
        return A_ENTOURER.matcher(neutre).find() ? "\"" + neutre.replace("\"", "\"\"") + "\"" : neutre;
    }
}
