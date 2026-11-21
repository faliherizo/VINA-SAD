package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port du répertoire des partenaires : fiches en versions, ententes et comptes rattachés (ADR-0047). */
public interface DepotPartenaires {

    void inscrire(Partenaire partenaire);

    /**
     * Ajoute une version à la fiche.
     *
     * @return faux si une autre version de ce rang a été inscrite entre la lecture et l'écriture; rien n'est
     *         alors écrit
     */
    boolean ajouterUneVersion(UUID partenaire, Partenaire.Version version);

    Optional<Partenaire> partenaire(ContexteAutorisation contexte, UUID identifiant);

    /** Les partenaires de l'établissement, par nom. */
    List<Partenaire> partenaires(ContexteAutorisation contexte);

    void inscrireUneEntente(EntenteDePartenariat entente);

    /** Les ententes du partenaire, les plus récentes d'abord. */
    List<EntenteDePartenariat> ententes(ContexteAutorisation contexte, UUID partenaire);

    void rattacher(CompteDePartenaire compte);

    /**
     * Inscrit le retrait du rattachement.
     *
     * @return faux s'il était déjà retiré; rien n'est alors écrit
     */
    boolean retirer(CompteDePartenaire retire);

    /** Les comptes rattachés au partenaire, retirés compris, les plus récents d'abord. */
    List<CompteDePartenaire> comptes(ContexteAutorisation contexte, UUID partenaire);

    /** Le rattachement actif de ce compte, s'il en a un. */
    Optional<CompteDePartenaire> rattachementActif(ContexteAutorisation contexte, String compte);
}
