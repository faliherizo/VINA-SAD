package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.ArrayList;
import java.util.List;

/**
 * Dépôt en mémoire des déclarations de consentement, fidèle au contrat de l'adaptateur JDBC : ajout
 * seul, rang unique par usager et finalité, lecture cloisonnée par établissement.
 */
public final class DeclarationsDeConsentementEnMemoire implements DepotDeclarationsDeConsentement {

    public final List<DeclarationDeConsentement> contenu = new ArrayList<>();
    /** Nombre de lectures, pour vérifier qu'un traitement sans finalité n'interroge pas le dépôt. */
    public int lectures;

    @Override
    public void ajouter(DeclarationDeConsentement declaration) {
        boolean concurrente = contenu.stream().anyMatch(existante -> existante.etablissement()
                .equals(declaration.etablissement()) && existante.usager().equals(declaration.usager())
                && existante.finalite().equals(declaration.finalite()) && existante.rang() == declaration.rang());
        if (concurrente) {
            throw new RegleMetierViolee("Une autre déclaration vient d'être consignée pour cette finalité.");
        }
        contenu.add(declaration);
    }

    @Override
    public List<DeclarationDeConsentement> deLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        lectures++;
        return contenu.stream().filter(declaration -> declaration.etablissement().equals(etablissement)
                && declaration.usager().equals(usager)).toList();
    }
}
