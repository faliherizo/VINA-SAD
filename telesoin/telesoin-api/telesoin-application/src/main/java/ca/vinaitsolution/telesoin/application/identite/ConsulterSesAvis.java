package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.AvisAuCompte;
import ca.vinaitsolution.telesoin.domain.identite.AvisIntrouvable;
import ca.vinaitsolution.telesoin.domain.identite.DepotAvisAuxComptes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Les avis du titulaire d'un compte, montrés à sa connexion jusqu'à ce qu'il en prenne connaissance (US-647,
 * ADR-0244) : par exemple, que son dossier a été regroupé avec un autre. Le compte est celui de la session — jamais un
 * paramètre de l'appelant —, et un avis d'un autre compte est introuvable, comme un avis qui n'existe pas.
 */
public class ConsulterSesAvis {

    private final DepotAvisAuxComptes avis;
    private final Clock horloge;

    public ConsulterSesAvis(DepotAvisAuxComptes avis, Clock horloge) {
        this.avis = avis;
        this.horloge = horloge;
    }

    /** Un avis tel que l'écran le montre : sa nature, que l'interface rédige dans la langue de la personne. */
    public record VueAvisAuCompte(String identifiant, String nature, String emisLe) {
    }

    /** Les avis non lus du compte de la session; aucun sans compte de connexion. */
    @Journalise(ActeJournalise.CONSULTER_SES_AVIS_DE_COMPTE)
    public List<VueAvisAuCompte> nonLus(ContexteAutorisation contexte, String compte) {
        if (compte == null || compte.isBlank()) {
            return List.of();
        }
        return avis.nonLusDe(contexte, compte).stream().map(ConsulterSesAvis::vue).toList();
    }

    /** Le compte de la session prend connaissance de cet avis; le refaire ne change rien. */
    @Journalise(ActeJournalise.PRENDRE_CONNAISSANCE_D_UN_AVIS_DE_COMPTE)
    public void prendreConnaissance(ContexteAutorisation contexte, String compte, UUID identifiant) {
        AvisAuCompte lu = avis.parIdentifiant(contexte, identifiant)
                .filter(trouve -> trouve.compte().equals(compte)).orElseThrow(AvisIntrouvable::new);
        avis.enregistrer(lu.lu(horloge.instant()));
    }

    private static VueAvisAuCompte vue(AvisAuCompte avis) {
        return new VueAvisAuCompte(avis.identifiant().toString(), avis.nature().name(), avis.emisLe().toString());
    }
}
