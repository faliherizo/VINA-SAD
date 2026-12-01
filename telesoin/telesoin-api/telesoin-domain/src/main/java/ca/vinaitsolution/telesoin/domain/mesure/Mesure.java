package ca.vinaitsolution.telesoin.domain.mesure;

import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Unite;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Mesure normalisée, telle que le domaine la connaît. Aucun format propre à un fabricant ne
 * parvient jusqu'ici : c'est l'adaptateur d'appareil qui traduit (décision d'architecture AD-08).
 *
 * <p>Fait clinique en écriture seule (AD-03) : une mesure n'est jamais modifiée. Une correction
 * produit une nouvelle mesure référençant celle qu'elle corrige.
 *
 * <p>Les <strong>deux horodatages sont distincts et tous deux obligatoires</strong> : l'heure de
 * prise et l'heure de réception. C'est ce qui rend calculable le délai de retransmission, donc les
 * barrières de connectivité du territoire (question 12 de l'avis), et ce qui permet de rattacher une
 * mesure retransmise trois jours plus tard à l'occurrence, au seuil et à l'usager qui étaient en
 * vigueur au moment où elle a été prise.
 */
public record Mesure(
        UUID identifiant,
        IdentifiantUsager usager,
        IdentifiantEtablissement etablissement,
        Parametre parametre,
        BigDecimal valeur,
        Unite unite,
        Instant priseA,
        Instant recueA,
        String numeroSerieAppareil,
        ModeCollecte modeCollecte,
        UUID mesureCorrigee) {

    public Mesure {
        Objects.requireNonNull(identifiant, "L'identifiant de la mesure est obligatoire.");
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.mesure.mesure-porte-toujours-son-usager-son",
                    "Une mesure porte toujours son usager et son établissement.");
        }
        if (parametre == null || valeur == null || unite == null) {
            throw new RegleMetierViolee("refus.domaine.mesure.mesure-porte-toujours-parametre-valeur-unite",
                    "Une mesure porte toujours un paramètre, une valeur et une unité.");
        }
        if (unite != parametre.uniteCanonique()) {
            throw new RegleMetierViolee("refus.domaine.mesure.unite-correspond-unite-canonique-parametre",
                    "L'unité {{unite}} ne correspond pas à l'unité canonique {{parametre}} du paramètre {{parametre2}}.",
                    ParametreDeRefus.texte("unite", String.valueOf(unite)),
                    ParametreDeRefus.texte("parametre", String.valueOf(parametre.uniteCanonique())),
                    ParametreDeRefus.texte("parametre2", String.valueOf(parametre)));
        }
        if (priseA == null || recueA == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.mesure.heures-prise-reception-toutes-deux-obligatoires", "Les heures de prise et de réception sont toutes deux obligatoires — leur écart est une donnée d'évaluation.");
        }
        /*
         * Réception antérieure à la prise : impossible — au-delà de la dérive d'horloge tolérée.
         *
         * La tolérance vaut ici comme au-dessus, et pour la même raison : l'heure de prise vient de
         * l'appareil, l'heure de réception du serveur, et leurs horloges ne s'accordent jamais à la
         * seconde. Sans elle, un oxymètre en avance de deux secondes voyait toutes ses mesures
         * refusées — ce que le simulateur a constaté, et ce qui aurait fait taire en production des
         * appareils qui fonctionnent.
         *
         * Le délai de transmission calculé plus bas est borné à zéro : une mesure « reçue avant
         * d'être prise » de trois secondes ne produit pas un délai négatif.
         */
        if (recueA.isBefore(priseA.minus(AVANCE_TOLEREE))) {
            throw new RegleMetierViolee("refus.domaine.mesure.mesure-peut-etre-recue-avant-avoir-ete-prise",
                    "Une mesure ne peut pas être reçue avant d'avoir été prise.");
        }
        if (modeCollecte == null) {
            throw new RegleMetierViolee("refus.domaine.mesure.mode-collecte-obligatoire",
                    "Le mode de collecte est obligatoire.");
        }
        if (modeCollecte.estInstrumentale() && (numeroSerieAppareil == null || numeroSerieAppareil.isBlank())) {
            throw new RegleMetierViolee(
                    "refus.domaine.mesure.mesure-instrumentale-doit-identifier-appareil", "Une mesure instrumentale doit identifier l'appareil qui l'a produite.");
        }
    }

    /** Fabrique d'une mesure transmise automatiquement par un appareil. */
    /**
     * Avance d'horloge tolérée sur l'heure de prise déclarée par un appareil.
     *
     * <p>Zéro auparavant, et c'est ce que le simulateur d'objets connectés a mis au jour : la
     * moindre seconde d'avance faisait refuser la mesure. Aucune horloge d'appareil ne s'aligne
     * exactement sur celle du serveur — un oxymètre à pile dérive de plusieurs secondes par
     * semaine —, et refuser sur cet écart aurait fait taire en production des appareils qui
     * fonctionnent.
     *
     * <p>Cinq minutes, et pas davantage : au-delà, ce n'est plus une dérive mais une date fausse.
     * La mesure se rangerait alors au mauvais jour et ne satisferait jamais l'occurrence attendue —
     * un défaut qu'on ne découvre qu'en analysant, quand il est trop tard pour le défaire.
     */
    public static final Duration AVANCE_TOLEREE = Duration.ofMinutes(5);

    /**
     * L'heure de prise déclarée est-elle plausible à cet instant ?
     *
     * <p>L'heure retenue reste celle que l'appareil déclare : la ramener à « maintenant »
     * réécrirait le dossier, et l'écart entre prise et réception est précisément ce que mesure le
     * délai de transmission.
     */
    public static boolean heureDePrisePlausible(Instant priseA, Instant maintenant) {
        return priseA != null && !priseA.isAfter(maintenant.plus(AVANCE_TOLEREE));
    }

    public static Mesure automatique(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                                     Parametre parametre, BigDecimal valeur, Instant priseA,
                                     Instant recueA, String numeroSerieAppareil) {
        return new Mesure(UUID.randomUUID(), usager, etablissement, parametre, valeur,
                parametre.uniteCanonique(), priseA, recueA, numeroSerieAppareil,
                ModeCollecte.AUTOMATIQUE, null);
    }

    /** Fabrique d'une mesure saisie par un humain — usager, proche, personnel de milieu de vie, intervenant. */
    public static Mesure saisie(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                                Parametre parametre, BigDecimal valeur, Instant priseA,
                                Instant recueA, ModeCollecte modeCollecte) {
        if (modeCollecte.estInstrumentale()) {
            throw new RegleMetierViolee("refus.domaine.mesure.mode-collecte-designe-transmission-automatique",
                    "Ce mode de collecte désigne une transmission automatique.");
        }
        return new Mesure(UUID.randomUUID(), usager, etablissement, parametre, valeur,
                parametre.uniteCanonique(), priseA, recueA, null, modeCollecte, null);
    }

    /** Délai écoulé entre la prise de la mesure et sa réception par la plateforme. */
    public Duration delaiDeTransmission() {
        Duration ecart = Duration.between(priseA, recueA);
        // Borné à zéro : une horloge d'appareil en léger avance produirait sinon un délai négatif,
        // qui fausserait la moyenne des délais de transmission — un indicateur d'évaluation.
        return ecart.isNegative() ? Duration.ZERO : ecart;
    }

    /**
     * Une mesure est dite transmise en différé lorsqu'elle parvient plus d'une heure après sa prise :
     * signe d'une coupure de réseau, d'une passerelle hors ligne ou d'un report de carnet.
     */
    public boolean estTransmiseEnDiffere() {
        return delaiDeTransmission().compareTo(Duration.ofHours(1)) > 0;
    }

    public Optional<String> appareil() {
        return Optional.ofNullable(numeroSerieAppareil);
    }
}
