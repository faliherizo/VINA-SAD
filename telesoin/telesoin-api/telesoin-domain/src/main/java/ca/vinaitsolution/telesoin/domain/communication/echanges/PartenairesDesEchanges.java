package ca.vinaitsolution.telesoin.domain.communication.echanges;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port de lecture des partenaires que l'établissement peut admettre dans un groupe transverse (ADR-0182, ADR-0047) :
 * un compte rattaché, sans retrait, à un partenaire actif. Les échanges ne lisent rien d'autre du répertoire.
 */
public interface PartenairesDesEchanges {

    /** Le partenaire actif au nom duquel ce compte agit, s'il en a un. */
    Optional<CompteDePartenaireAdmissible> duCompte(ContexteAutorisation contexte, String compte);

    /** Les comptes rattachés aux partenaires actifs de l'établissement, à inviter dans un groupe. */
    List<CompteDePartenaireAdmissible> admissibles(ContexteAutorisation contexte);

    /** Un compte rattaché à un partenaire actif, et le nom de ce partenaire. */
    record CompteDePartenaireAdmissible(String compte, UUID partenaire, String nomDuPartenaire) {
    }
}
