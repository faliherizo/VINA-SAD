package ca.vinaitsolution.telesoin.application.modele;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements.Inscription;
import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements.VueEtablissement;
import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModeles;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication;

/**
 * DYN-06 — inscrire un établissement en lui appliquant, dans le même geste, le modèle choisi.
 *
 * <p>Le modèle est vérifié <em>avant</em> l'inscription : un code de modèle erroné ne laisse pas
 * derrière lui un établissement inscrit sans le paramétrage qu'on croyait lui donner.
 *
 * <p>L'application <strong>aligne</strong> : l'établissement est neuf, il n'a encore rien choisi
 * que le modèle pourrait défaire, et ce qu'il a reçu à l'inscription — les valeurs semées par la
 * plateforme — doit céder au paramétrage éprouvé par le pilote. Le rapport est conservé comme celui
 * de toute application; si elle échouait en cours de route, la réappliquer depuis l'écran des
 * modèles reprend là où elle s'est arrêtée, puisqu'elle est idempotente.
 */
public class InscrireSelonUnModele {

    private final GererLesEtablissements etablissements;
    private final GererLesModeles gererLesModeles;
    private final DepotModeles modeles;

    public InscrireSelonUnModele(GererLesEtablissements etablissements, GererLesModeles gererLesModeles,
                                 DepotModeles modeles) {
        this.etablissements = etablissements;
        this.gererLesModeles = gererLesModeles;
        this.modeles = modeles;
    }

    /** L'établissement inscrit, et ce que le modèle y a fait. */
    public record Inscrit(VueEtablissement etablissement, RapportDApplication rapport) {
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT)
    public Inscrit inscrire(ContexteAutorisation contexte, Inscription demande, String modele) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        if (modeles.parCode(modele).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.modele.aucun-modele-etablissement-ete-inscrit",
                    "Aucun modèle « {{modele}} » : l'établissement n'a pas été inscrit.",
                    ParametreDeRefus.texte("modele", String.valueOf(modele)));
        }
        VueEtablissement inscrit = etablissements.inscrire(contexte, demande);
        return new Inscrit(inscrit, gererLesModeles.appliquer(contexte, inscrit.code(), modele, true));
    }
}
