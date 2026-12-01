package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Signes vitaux relevés au cours d'une consultation.
 *
 * <p>Tous facultatifs — on ne prend pas systématiquement tous les signes —, mais chacun
 * <strong>borné</strong> et, pour la température, accompagné de sa voie de mesure. Le modèle est
 * repris de la fiche d'appel du socle Info-Santé, qui porte les mêmes champs pour les mêmes raisons.
 *
 * <p>Les bornes ne sont pas des plages de normalité : ce sont des bornes de <em>plausibilité</em>.
 * Une température de 3,7 °C est une virgule mal placée, une fréquence cardiaque de 4 000 est une
 * frappe en trop. Les refuser à la saisie évite qu'elles polluent silencieusement toute moyenne
 * calculée ensuite ; refuser une valeur simplement anormale, en revanche, empêcherait de consigner
 * précisément ce qui motive la consultation.
 */
/*
 * La voie de mesure est une valeur du référentiel « voie-de-temperature » de l'établissement
 * (ex-énumération, FONC-T03), référencée par son identifiant.
 */
public record SignesVitaux(
        BigDecimal temperature,
        IdentifiantValeur voieDeTemperature,
        Integer tensionSystolique,
        Integer tensionDiastolique,
        Integer frequenceCardiaque,
        Integer frequenceRespiratoire,
        Integer saturation,
        BigDecimal glycemie,
        BigDecimal poids) {

    /** Référentiel des voies de mesure de la température. */
    public static final String REFERENTIEL_DE_LA_VOIE = "voie-de-temperature";

    public SignesVitaux {
        if (temperature != null) {
            exigerDansLIntervalle("La température", temperature, "25", "45", "°C");
            if (voieDeTemperature == null) {
                throw new RegleMetierViolee(
                        "refus.domaine.sante.temperature-consigne-avec-sa-voie-mesure-38-2-c", "Une température se consigne avec sa voie de mesure : 38,2 °C par voie "
                                + "axillaire et par voie rectale ne décrivent pas le même état.");
            }
        }
        if (temperature == null && voieDeTemperature != null) {
            throw new RegleMetierViolee("refus.domaine.sante.voie-mesure-sans-temperature-releve-rien",
                    "Une voie de mesure sans température ne relève rien.");
        }
        exigerEntier("La tension systolique", tensionSystolique, 40, 300, "mm Hg");
        exigerEntier("La tension diastolique", tensionDiastolique, 20, 200, "mm Hg");
        if (tensionSystolique != null && tensionDiastolique != null
                && tensionDiastolique >= tensionSystolique) {
            throw new RegleMetierViolee(
                    "refus.domaine.sante.tension-diastolique-peut-atteindre-systolique", "La tension diastolique ne peut pas atteindre la systolique — les deux valeurs "
                            + "sont probablement inversées.");
        }
        exigerEntier("La fréquence cardiaque", frequenceCardiaque, 20, 250, "battements par minute");
        exigerEntier("La fréquence respiratoire", frequenceRespiratoire, 4, 80, "par minute");
        exigerEntier("La saturation", saturation, 40, 100, "%");
        if (glycemie != null) {
            exigerDansLIntervalle("La glycémie", glycemie, "0.5", "60", "mmol/L");
        }
        if (poids != null) {
            exigerDansLIntervalle("Le poids", poids, "1", "400", "kg");
        }
    }

    /** Aucun signe relevé — l'état d'une consultation qui n'en a pas pris. */
    public static SignesVitaux aucun() {
        return new SignesVitaux(null, null, null, null, null, null, null, null, null);
    }

    public boolean estVide() {
        return temperature == null && tensionSystolique == null && tensionDiastolique == null
                && frequenceCardiaque == null && frequenceRespiratoire == null && saturation == null
                && glycemie == null && poids == null;
    }

    /**
     * Rendu lisible des signes relevés, unités comprises.
     *
     * <p>Sert à l'affichage et à l'aide à l'interprétation. Les unités ne sont jamais omises : un
     * nombre nu se lit dans l'unité de celui qui le lit.
     */
    public List<String> lignesLisibles(java.util.function.Function<IdentifiantValeur, String> libelleDeLaVoie) {
        List<String> lignes = new ArrayList<>();
        if (temperature != null) {
            lignes.add("Température : %s °C (%s)".formatted(temperature,
                    libelleDeLaVoie.apply(voieDeTemperature).toLowerCase(java.util.Locale.FRENCH)));
        }
        if (tensionSystolique != null || tensionDiastolique != null) {
            lignes.add("Tension artérielle : %s/%s mm Hg".formatted(
                    tensionSystolique == null ? "—" : tensionSystolique,
                    tensionDiastolique == null ? "—" : tensionDiastolique));
        }
        if (frequenceCardiaque != null) {
            lignes.add("Fréquence cardiaque : %d/min".formatted(frequenceCardiaque));
        }
        if (frequenceRespiratoire != null) {
            lignes.add("Fréquence respiratoire : %d/min".formatted(frequenceRespiratoire));
        }
        if (saturation != null) {
            lignes.add("Saturation en oxygène : %d %%".formatted(saturation));
        }
        if (glycemie != null) {
            lignes.add("Glycémie : %s mmol/L".formatted(glycemie));
        }
        if (poids != null) {
            lignes.add("Poids : %s kg".formatted(poids));
        }
        return List.copyOf(lignes);
    }

    public Optional<IdentifiantValeur> voieEventuelle() {
        return Optional.ofNullable(voieDeTemperature);
    }

    private static void exigerEntier(String nom, Integer valeur, int minimum, int maximum,
                                     String unite) {
        if (valeur == null) {
            return;
        }
        if (valeur < minimum || valeur > maximum) {
            throw new RegleMetierViolee("refus.domaine.sante.relevee-hors-toute-plage-plausible-verifiez-saisie",
                    "{{nom}} relevée ({{valeur}} {{unite}}) est hors de toute plage plausible : vérifiez la saisie.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)),
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)),
                    ParametreDeRefus.texte("unite", String.valueOf(unite)));
        }
    }

    private static void exigerDansLIntervalle(String nom, BigDecimal valeur, String minimum,
                                              String maximum, String unite) {
        if (valeur.compareTo(new BigDecimal(minimum)) < 0
                || valeur.compareTo(new BigDecimal(maximum)) > 0) {
            throw new RegleMetierViolee("refus.domaine.sante.relevee-hors-toute-plage-plausible-verifiez-saisie",
                    "{{nom}} relevée ({{valeur}} {{unite}}) est hors de toute plage plausible : vérifiez la saisie.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)),
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)),
                    ParametreDeRefus.texte("unite", String.valueOf(unite)));
        }
    }
}
