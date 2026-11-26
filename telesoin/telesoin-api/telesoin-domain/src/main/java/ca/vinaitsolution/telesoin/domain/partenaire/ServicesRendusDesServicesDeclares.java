package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;
import java.util.UUID;

/**
 * Port du suivi des services rendus (critère 8.5, ADR-0135) : un service déclaré reconnu devient le service rendu de
 * l'occurrence planifiée qu'il concerne, s'il en est une. Le module des partenaires ne lit ni n'écrit aucun service
 * rendu : il reçoit ce qui a été rattaché, et le garde.
 */
@FunctionalInterface
public interface ServicesRendusDesServicesDeclares {

    /**
     * Le service rendu créé pour ce service reconnu sur ce mandat; vide si aucune occurrence ne le porte — il reste
     * alors une déclaration.
     */
    Optional<Rattachement> rattacher(ContexteAutorisation contexte, Mandat mandat, ServiceDeclareParLePartenaire reconnu);

    /** Aucun suivi des services rendus : rien ne se rattache. */
    static ServicesRendusDesServicesDeclares aucun() {
        return (contexte, mandat, reconnu) -> Optional.empty();
    }

    /** L'occurrence concernée et le service rendu qui porte désormais le service déclaré. */
    record Rattachement(UUID occurrence, UUID serviceRendu) {
        public Rattachement {
            if (occurrence == null || serviceRendu == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.rattachement-complet",
                        "Un rattachement nomme l'occurrence et le service rendu.");
            }
        }
    }
}
