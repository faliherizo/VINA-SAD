package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Une exception ponctuelle à l'horaire type, pour un jour donné (critère 5.1 du Devis, ADR-0033) : ce
 * jour-là, les quarts qui y commencent sont remplacés par les plages de l'exception — aucune plage, et le
 * jour n'est pas travaillé; d'autres heures, et ce sont elles qui comptent.
 *
 * <p>Distincte de l'absence : une exception change ce qui était prévu (un échange de quart, une journée
 * de formation qui commence plus tôt), une absence retire du temps prévu sans le remplacer. Comme
 * l'horaire, elle ne s'inscrit pas pour un jour passé; elle s'annule avec un motif, sans s'effacer.
 */
public record ExceptionDHoraire(UUID identifiant, IdentifiantEtablissement etablissement, String intervenant,
                                LocalDate date, List<PlageDuJour> plages, String motif, String auteur,
                                Instant consigneA, Annulation annulation) {

    public ExceptionDHoraire {
        if (identifiant == null || etablissement == null || auteur == null || auteur.isBlank() || consigneA == null) {
            throw new RegleMetierViolee("refus.domaine.horaire.exception-horaire-appartient-etablissement-nomme",
                    "Une exception d'horaire appartient à un établissement, et nomme son auteur "
                    + "et sa date.");
        }
        if (intervenant == null || intervenant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.horaire.exception-horaire-nomme-son-intervenant",
                    "Une exception d'horaire nomme son intervenant.");
        }
        if (date == null) {
            throw new RegleMetierViolee("refus.domaine.horaire.exception-horaire-vise-jour",
                    "Une exception d'horaire vise un jour.");
        }
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.horaire.exception-horaire-dit-pourquoi-motif-obligatoire",
                    "Une exception d'horaire dit pourquoi : le motif est obligatoire.");
        }
        motif = motif.strip();
        if (motif.length() > Annulation.MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.horaire.motif-tient-caracteres",
                    "Le motif tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(Annulation.MOTIF_MAXIMAL)));
        }
        intervenant = intervenant.strip();
        plages = plages == null ? List.of()
                : plages.stream().sorted(Comparator.comparing(PlageDuJour::debut)).toList();
        exigerDesPlagesDisjointes(plages);
    }

    /** Une exception nouvelle, refusée pour un jour déjà passé au calendrier de l'établissement. */
    public static ExceptionDHoraire prevoir(UUID identifiant, IdentifiantEtablissement etablissement,
                                            String intervenant, LocalDate date, List<PlageDuJour> plages,
                                            String motif, HoraireType.Acte acte) {
        if (date != null && date.isBefore(acte.aujourdHui())) {
            throw new RegleMetierViolee("refus.domaine.horaire.exception-horaire-vise-jour-passe-choisissez-aujourd",
                    "Une exception d'horaire ne vise pas un jour passé : choisissez aujourd'hui ({{acte}}) ou plus tard.",
                    ParametreDeRefus.texte("acte", String.valueOf(acte.aujourdHui())));
        }
        return new ExceptionDHoraire(identifiant, etablissement, intervenant, date, plages, motif, acte.auteur(),
                acte.le(), null);
    }

    public boolean estActive() {
        return annulation == null;
    }

    public Optional<Annulation> annulationEventuelle() {
        return Optional.ofNullable(annulation);
    }

    /** La même exception, annulée; une seule annulation, jamais réécrite. */
    public ExceptionDHoraire annuler(Annulation annulation) {
        if (!estActive()) {
            throw new RegleMetierViolee("refus.domaine.horaire.exception-horaire-deja-annulee",
                    "Cette exception d'horaire est déjà annulée.");
        }
        return new ExceptionDHoraire(identifiant, etablissement, intervenant, date, plages, motif, auteur, consigneA,
                annulation);
    }

    private static void exigerDesPlagesDisjointes(List<PlageDuJour> plages) {
        for (int i = 1; i < plages.size(); i++) {
            PlageDuJour precedente = plages.get(i - 1);
            int finPrecedente = precedente.debut().toSecondOfDay() + precedente.dureeEnSecondes();
            if (plages.get(i).debut().toSecondOfDay() < finPrecedente) {
                throw new RegleMetierViolee("refus.domaine.horaire.deux-plages-exception-chevauchent",
                        "Deux plages de l'exception se chevauchent : à {{precedente}} et à {{i}}.",
                        ParametreDeRefus.texte("precedente", String.valueOf(precedente.debut())),
                        ParametreDeRefus.texte("i", String.valueOf(plages.get(i).debut())));
            }
        }
    }
}
