package ca.vinaitsolution.telesoin.domain.identite;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Les liaisons préparées ouvertes d'un établissement, et les règles qui les gardent cohérentes entre elles (ADR-0261) :
 * une seule ouverte par compte, et jamais deux comptes qui attendent la même personne.
 */
public record LiaisonsPreparees(List<LiaisonPreparee> ouvertes) {

    public LiaisonsPreparees {
        ouvertes = ouvertes == null ? List.of() : ouvertes.stream().filter(LiaisonPreparee::estOuverte).toList();
    }

    /** La liaison ouverte de ce compte, échue ou non. */
    public Optional<LiaisonPreparee> duCompte(String compte) {
        return ouvertes.stream().filter(liaison -> liaison.compte().equals(compte)).findFirst();
    }

    /**
     * La liaison que cette identité attestée ouvre, à cet instant. S'il y en avait deux — ce que la préparation
     * refuse —, aucune : la personne ne doit pas entrer dans un compte choisi au hasard.
     */
    public Optional<LiaisonPreparee> attesteePar(IdentiteAttestee identite, Instant maintenant) {
        List<LiaisonPreparee> concordantes = ouvertes.stream()
                .filter(liaison -> liaison.estAttesteePar(identite, maintenant)).toList();
        return concordantes.size() == 1 ? Optional.of(concordantes.get(0)) : Optional.empty();
    }

    /** Un autre compte attend-il déjà cette personne? */
    public boolean attendueAilleurs(AttenteDeLiaison attente, String compte, Instant maintenant) {
        return ouvertes.stream().anyMatch(liaison -> !liaison.compte().equals(compte)
                && liaison.estEnAttenteA(maintenant) && liaison.attente().recoupe(attente));
    }
}
