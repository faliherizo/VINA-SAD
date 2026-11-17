package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeLivraison;
import ca.vinaitsolution.telesoin.domain.plateforme.Nouveautes;
import ca.vinaitsolution.telesoin.domain.plateforme.SourceDeLaVersion;

/**
 * FONC-S12 — toute personne connectée voit la version servie et ce que les livraisons ont apporté
 * (Contrat 10.17, 10.21).
 *
 * <p>Aucune habilitation particulière : la version et les notes ne portent sur aucun dossier, et un
 * usager a autant de raisons qu'un pilote de savoir ce qui a changé dans l'outil qu'il utilise.
 */
public class ConsulterLesNouveautes {

    private final SourceDeLaVersion version;
    private final DepotNotesDeLivraison notes;

    public ConsulterLesNouveautes(SourceDeLaVersion version, DepotNotesDeLivraison notes) {
        this.version = version;
        this.notes = notes;
    }

    public Nouveautes executer() {
        return new Nouveautes(version.versionServie(), notes.toutes());
    }
}
