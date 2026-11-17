package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import java.util.List;
import java.util.Optional;

/** Port de lecture et d'écriture de la structure organisationnelle. */
public interface DepotOrganisation {

    void enregistrerTerritoire(Territoire territoire);

    void enregistrerPointDeService(PointDeService pointDeService);

    void enregistrerEquipe(Equipe equipe);

    List<Territoire> territoires(ContexteAutorisation contexte);

    List<PointDeService> pointsDeService(ContexteAutorisation contexte, String codeTerritoire);

    List<Equipe> equipes(ContexteAutorisation contexte, String codePointDeService);

    /** Équipes dont l'utilisateur courant est membre — sert le filtrage par défaut, pas le droit. */
    List<Equipe> equipesDe(ContexteAutorisation contexte, String identifiantUtilisateur);

    Optional<Equipe> equipe(ContexteAutorisation contexte, IdentifiantEquipe identifiant);

    Optional<Territoire> territoire(ContexteAutorisation contexte, String code);

    Optional<PointDeService> pointDeService(ContexteAutorisation contexte, String code);
}
