package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.communication.echanges.PartenairesDesEchanges;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Les comptes de partenaires actifs, tels que l'essai les déclare (ADR-0182). */
public class PartenairesDesEchangesDEssai implements PartenairesDesEchanges {

    private final List<CompteDePartenaireAdmissible> admissibles = new ArrayList<>();

    public PartenairesDesEchangesDEssai avec(CompteDePartenaireAdmissible admissible) {
        admissibles.add(admissible);
        return this;
    }

    /** Le partenaire devient inactif, ou le rattachement est retiré : le compte n'est plus admissible. */
    public void retirer(String compte) {
        admissibles.removeIf(admissible -> admissible.compte().equals(compte));
    }

    @Override
    public Optional<CompteDePartenaireAdmissible> duCompte(ContexteAutorisation contexte, String compte) {
        return admissibles.stream().filter(admissible -> admissible.compte().equals(compte)).findFirst();
    }

    @Override
    public List<CompteDePartenaireAdmissible> admissibles(ContexteAutorisation contexte) {
        return List.copyOf(admissibles);
    }
}
