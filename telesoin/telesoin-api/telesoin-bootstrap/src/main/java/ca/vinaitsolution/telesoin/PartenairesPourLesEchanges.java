package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.communication.echanges.PartenairesDesEchanges;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Adaptateur du port {@link PartenairesDesEchanges} (ADR-0182, ADR-0047), tenu à la racine de composition : le module
 * de communication ne lit pas le répertoire des partenaires. Un compte est admissible s'il est rattaché, sans retrait,
 * à un partenaire actif de l'établissement.
 */
public class PartenairesPourLesEchanges implements PartenairesDesEchanges {

    private final DepotPartenaires partenaires;

    public PartenairesPourLesEchanges(DepotPartenaires partenaires) {
        this.partenaires = partenaires;
    }

    @Override
    public Optional<CompteDePartenaireAdmissible> duCompte(ContexteAutorisation contexte, String compte) {
        return partenaires.rattachementActif(contexte, compte)
                .flatMap(rattachement -> partenaires.partenaire(contexte, rattachement.partenaire())
                        .filter(Partenaire::estActif)
                        .map(partenaire -> admissible(rattachement, partenaire)));
    }

    @Override
    public List<CompteDePartenaireAdmissible> admissibles(ContexteAutorisation contexte) {
        return partenaires.partenaires(contexte).stream().filter(Partenaire::estActif)
                .flatMap(partenaire -> partenaires.comptes(contexte, partenaire.identifiant()).stream()
                        .filter(CompteDePartenaire::estActif)
                        .map(rattachement -> admissible(rattachement, partenaire)))
                .sorted(Comparator.comparing(CompteDePartenaireAdmissible::nomDuPartenaire)
                        .thenComparing(CompteDePartenaireAdmissible::compte))
                .toList();
    }

    private static CompteDePartenaireAdmissible admissible(CompteDePartenaire rattachement, Partenaire partenaire) {
        return new CompteDePartenaireAdmissible(rattachement.compte(), partenaire.identifiant(),
                partenaire.fiche().nom());
    }
}
