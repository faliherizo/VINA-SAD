package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Port des demandes de services, toujours lues dans l'établissement du contexte (ADR-0029). */
public interface DepotDemandes {

    /**
     * Enregistre l'état courant et ajoute à l'historique les {@link DemandeDeService#nouveauxEvenements()
     * lignes nouvelles} qui n'y sont pas encore : un second enregistrement n'écrit aucune ligne.
     */
    void enregistrer(DemandeDeService demande);

    Optional<DemandeDeService> demande(ContexteAutorisation contexte, UUID identifiant);

    /** L'historique conservé de la demande, dans l'ordre où ses pas ont été consignés. */
    List<EvenementDeDemande> historique(ContexteAutorisation contexte, UUID demande);

    /**
     * Les demandes de cet usager dans l'établissement du contexte, ouvertes ou fermées, les plus récentes
     * d'abord (chronologie du dossier, ADR-0042). La portée d'équipe s'applique à la lecture, demande par
     * demande.
     */
    List<DemandeDeService> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);

    /**
     * Une page de la file, filtrée en base sur la catégorie et la portée — filtrer une page déjà lue
     * ferait mentir la pagination. L'ordre est celui de la priorité (rang), puis de l'échéance, puis de
     * la réception : les plus pressantes d'abord.
     */
    Page<DemandeDeService> file(ContexteAutorisation contexte, Critere critere, PorteeDeLecture portee,
                                Pagination pagination);

    /** Le nombre de demandes de chaque catégorie, dans la même portée que la file. */
    Map<CategorieDeFile, Long> compteurs(ContexteAutorisation contexte, Lecture lecture, PorteeDeLecture portee);

    /**
     * Ce que la file doit savoir pour classer : l'instant de lecture (échues) et les priorités que
     * l'établissement déclare urgentes.
     */
    record Lecture(Instant maintenant, Set<IdentifiantValeur> prioritesUrgentes) {

        public Lecture {
            prioritesUrgentes = Set.copyOf(prioritesUrgentes);
        }
    }

    /**
     * Catégorie de la file, service et territoire si l'on n'en regarde qu'un (US-574, Q-E02-1). Le territoire
     * est le code tel que la demande le porte, en majuscules : un code saisi en minuscules ou entouré de blancs
     * désigne le même territoire.
     */
    record Critere(CategorieDeFile categorie, Optional<IdentifiantValeur> service, Optional<String> territoire,
                   Lecture lecture) {

        public Critere {
            categorie = categorie == null ? CategorieDeFile.OUVERTES : categorie;
            service = service == null ? Optional.empty() : service;
            territoire = territoire == null ? Optional.empty()
                    : territoire.map(String::strip).filter(code -> !code.isEmpty()).map(String::toUpperCase);
        }
    }
}
