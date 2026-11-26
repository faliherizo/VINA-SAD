package ca.vinaitsolution.telesoin.domain.alerte;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de persistance des alertes. */
public interface DepotAlertes {

    void enregistrer(Alerte alerte);

    Optional<Alerte> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /**
     * File de travail de l'intervenant : alertes ouvertes de son établissement, les plus prioritaires
     * d'abord, paginée et filtrée par niveau et par portée en base.
     *
     * <p>Le filtrage doit avoir lieu en base et non sur la page reçue : filtrer vingt-cinq lignes
     * déjà sélectionnées donnerait une liste tantôt vide tantôt incomplète, sans rapport avec le
     * critère demandé. La portée l'est pour la même raison : une alerte relève de l'équipe
     * responsable qu'elle porte, celle que vérifie son traitement.
     */
    Page<Alerte> fileOuverte(ContexteAutorisation contexte, java.util.Set<NiveauAlerte> niveaux,
                             PorteeDeLecture portee, Pagination pagination);

    /**
     * Compteurs de la file entière.
     *
     * <p>Indispensables dès lors que la file est paginée : les indicateurs de tête doivent porter
     * sur l'ensemble des alertes ouvertes, pas sur les vingt-cinq visibles. Une interface qui
     * compterait la page affichée annoncerait « 2 urgentes » là où il y en a quarante.
     */
    CompteursAlertes compteurs(ContexteAutorisation contexte, PorteeDeLecture portee);

    /** Photographie chiffrée de la file, calculée en base plutôt qu'en mémoire. */
    record CompteursAlertes(long ouvertes, long prioritaires, long nonConsultees,
                            java.time.Instant plusAnciennementGenereeA) {
    }

    List<Alerte> parUsager(ContexteAutorisation contexte, IdentifiantUsager usager, int limite);

    /**
     * Les alertes de l'usager, page par page, de la plus anciennement générée à la plus récente — identifiant en second critère, pour un ordre total :
     * l'export du dossier les lit toutes, sans plafond et sans les tenir toutes dans une seule requête (ADR-0130).
     */
    List<Alerte> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager, Pagination pagination);

}
