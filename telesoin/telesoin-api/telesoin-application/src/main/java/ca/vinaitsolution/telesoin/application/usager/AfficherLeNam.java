package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;

/**
 * Le NAM entier d'un usager, rendu à qui le demande expressément (critère 3.2 du Devis; maquette E05, Q-E05-2;
 * ADR-0181, note 3).
 *
 * <p>L'espace de l'usager montre le NAM masqué (« TREL •••• 1216 »). Le voir en entier est un geste distinct, et ce
 * geste est consigné au journal des accès par {@link Journalise} : l'acte, l'auteur, l'usager et l'heure — jamais
 * le NAM lui-même, que la ligne du journal ne doit pas recopier. Un refus (permission absente, usager hors de
 * l'établissement) y entre aussi, comme tout acte refusé.
 *
 * <p>Même permission que la fiche : qui lit la fiche lit déjà l'identité de l'usager; le geste n'ouvre aucun droit
 * nouveau, il rend la lecture traçable.
 */
public class AfficherLeNam {

    private final DepotUsagers usagers;

    public AfficherLeNam(DepotUsagers usagers) {
        this.usagers = usagers;
    }

    /** Le NAM tel qu'il est inscrit, et sa présentation lisible en trois groupes. */
    public record VueNam(String nam, String namFormate) {

        static VueNam de(NumeroAssuranceMaladie nam) {
            return new VueNam(nam.valeur(), nam.formate());
        }
    }

    @Journalise(ActeJournalise.CONSULTER_LE_NAM_D_UN_USAGER)
    public VueNam afficher(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("usager.fiches.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_PILOTAGE);
        return usagers.parIdentifiant(contexte, usager)
                .map(personne -> VueNam.de(personne.nam()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.usager.aucune-fiche-usager",
                        "Aucune fiche pour cet usager."));
    }
}
