package ca.vinaitsolution.telesoin.domain.demarrage;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port des rapports d'import de démarrage exécutés (critère 19.13, ADR-0128); une simulation n'en laisse aucun. */
public interface DepotRapportsDeDemarrage {

    /** Ce que la liste des imports montre d'un rapport, sans ses lignes. */
    record Resume(UUID identifiant, String auteur, Instant le, String nomFichier, String empreinte,
                  RapportDeDemarrage.Comptes comptes) {
    }

    void enregistrer(RapportDeDemarrage rapport);

    /** Les plus récents d'abord. */
    List<Resume> recents(ContexteAutorisation contexte, int limite);

    Optional<RapportDeDemarrage> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);
}
