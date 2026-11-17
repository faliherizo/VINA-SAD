package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de persistance des consentements. */
public interface DepotConsentements {

    void enregistrer(Consentement consentement);

    Optional<Consentement> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Tous les consentements d'un usager, révoqués compris : la traçabilité l'exige. */
    List<Consentement> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);

    /**
     * Consentements dont un tiers bénéficie, actifs ou non. C'est cette lecture qui décide, à
     * chaque requête, de ce qu'un proche aidant a le droit de voir — jamais un état conservé côté
     * client.
     */
    List<Consentement> dontBeneficie(String beneficiaire);
}
