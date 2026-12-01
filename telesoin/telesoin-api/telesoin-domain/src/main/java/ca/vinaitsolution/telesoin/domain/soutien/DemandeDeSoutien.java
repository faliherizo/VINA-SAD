package ca.vinaitsolution.telesoin.domain.soutien;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.EnumSet;
import java.util.Set;

/**
 * Ce que le soutien demande : pourquoi (motif et billet de la demande de soutien), pour lire quoi
 * (portées) et pour combien d'heures. La durée se compte à partir de l'approbation, non de la demande.
 */
public record DemandeDeSoutien(String motif, String referenceDuBillet, Set<PorteeDuSoutien> portees, int heures) {

    public static final int LONGUEUR_DU_MOTIF = 1000;
    public static final int LONGUEUR_DE_LA_REFERENCE = 64;

    public DemandeDeSoutien {
        if (motif == null || motif.isBlank() || motif.length() > LONGUEUR_DU_MOTIF) {
            throw new RegleMetierViolee("refus.domaine.soutien.demande-acces-soutien-motive-plus-caracteres",
                    "Une demande d'accès de soutien se motive (au plus {{longueurDuMotif}} caractères).",
                    ParametreDeRefus.texte("longueurDuMotif", String.valueOf(LONGUEUR_DU_MOTIF)));
        }
        if (referenceDuBillet == null || referenceDuBillet.isBlank()
                || referenceDuBillet.length() > LONGUEUR_DE_LA_REFERENCE) {
            throw new RegleMetierViolee("refus.domaine.soutien.demande-acces-soutien-cite-billet-plus-caracteres",
                    "Une demande d'accès de soutien cite son billet (au plus {{longueurDeLaReference}} caractères).",
                    ParametreDeRefus.texte("longueurDeLaReference", String.valueOf(LONGUEUR_DE_LA_REFERENCE)));
        }
        if (portees == null || portees.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.soutien.demande-acces-soutien-nomme-moins-portee",
                    "Une demande d'accès de soutien nomme au moins une portée.");
        }
        if (heures < 1) {
            throw new RegleMetierViolee("refus.domaine.soutien.acces-soutien-dure-moins-heure",
                    "Un accès de soutien dure au moins une heure.");
        }
        portees = Set.copyOf(EnumSet.copyOf(portees));
    }
}
