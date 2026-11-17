package ca.vinaitsolution.telesoin.domain.alerte;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de persistance des alertes. */
public interface DepotAlertes {

    void enregistrer(Alerte alerte);

    Optional<Alerte> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** File de travail de l'intervenant : alertes ouvertes de son établissement, les plus prioritaires d'abord. */
    /**
     * File paginée, filtrée par niveau en base.
     *
     * <p>Le filtrage doit avoir lieu en base et non sur la page reçue : filtrer vingt-cinq lignes
     * déjà sélectionnées donnerait une liste tantôt vide tantôt incomplète, sans rapport avec le
     * critère demandé.
     */
    Page<Alerte> fileOuverte(ContexteAutorisation contexte, java.util.Set<NiveauAlerte> niveaux,
                             Pagination pagination);

    /**
     * Compteurs de la file entière.
     *
     * <p>Indispensables dès lors que la file est paginée : les indicateurs de tête doivent porter
     * sur l'ensemble des alertes ouvertes, pas sur les vingt-cinq visibles. Une interface qui
     * compterait la page affichée annoncerait « 2 urgentes » là où il y en a quarante.
     */
    CompteursAlertes compteurs(ContexteAutorisation contexte);

    /** Photographie chiffrée de la file, calculée en base plutôt qu'en mémoire. */
    record CompteursAlertes(long ouvertes, long prioritaires, long nonConsultees,
                            java.time.Instant plusAnciennementGenereeA) {
    }

    List<Alerte> parUsager(ContexteAutorisation contexte, IdentifiantUsager usager, int limite);
}
