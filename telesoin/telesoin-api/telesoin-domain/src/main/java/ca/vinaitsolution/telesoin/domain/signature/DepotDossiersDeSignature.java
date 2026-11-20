package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/**
 * Dossiers de signature (Liquibase 087, ADR-0041), en ajout seul : ce port n'offre ni modification ni
 * suppression, et la base les refuse hors d'une destruction sur instruction. Chaque lecture est bornée à
 * l'établissement.
 *
 * <p>C'est aussi par ce port qu'un autre contexte apprend qu'un document est signé — et qu'il ne se
 * modifie donc plus, mais se corrige par ajout.
 */
public interface DepotDossiersDeSignature {

    /**
     * Enregistre la signature de l'auteur. Deux signatures concurrentes du même document ne passent pas
     * toutes deux : la seconde lève {@link ActeDeSignatureEnConflit}.
     */
    void ouvrir(DossierDeSignature dossier);

    /**
     * Ajoute le dernier acte du dossier. Deux décisions concurrentes sur la même étape ne passent pas
     * toutes deux : la seconde lève {@link ActeDeSignatureEnConflit}.
     */
    void consigner(DossierDeSignature dossier);

    Optional<DossierDeSignature> dossier(IdentifiantEtablissement etablissement, DocumentSignable.Reference reference);

    /** Les dossiers de l'établissement dont une cosignature ou une approbation reste à décider. */
    List<DossierDeSignature> enAttente(IdentifiantEtablissement etablissement);
}
