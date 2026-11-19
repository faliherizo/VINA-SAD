package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port des saisies progressives (critère 4.5), toujours lues dans l'établissement du contexte. */
public interface DepotSaisiesEnCours {

    void enregistrer(SaisieEnCours saisie);

    /**
     * Enregistre la fiche produite et la saisie qui se ferme, ensemble ou pas du tout : une fiche sans
     * saisie close se finaliserait deux fois, une saisie close sans fiche aurait perdu la saisie.
     */
    void finaliser(SaisieEnCours saisie, ReponseQuestionnaire fiche);

    Optional<SaisieEnCours> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Saisies d'un usager, en cours ou closes, les plus récentes d'abord. */
    List<SaisieEnCours> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager, int limite);
}
