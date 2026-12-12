package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotSaisiesEnCours;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.SaisieEnCours;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des saisies progressives (critère 4.5, Liquibase 079; ADR-0229). Toute lecture est bornée à
 * l'établissement du contexte. Une saisie close ne se modifie plus : la base le garantit par déclencheur.
 */
@Repository
public class DepotSaisiesEnCoursJpa implements DepotSaisiesEnCours {

    private final SaisiesEnCoursRepository saisies;
    private final Repositories.ReponseQuestionnaireRepository fiches;

    public DepotSaisiesEnCoursJpa(SaisiesEnCoursRepository saisies,
                                  Repositories.ReponseQuestionnaireRepository fiches) {
        this.saisies = saisies;
        this.fiches = fiches;
    }

    @Override
    @Transactional
    public void enregistrer(SaisieEnCours saisie) {
        saisies.findByIdentifiantAndEtablissement(saisie.identifiant(), saisie.etablissement().code())
                .ifPresentOrElse(ligne -> ligne.actualiser(saisie), () -> saisies.save(SaisieEnCoursJpa.de(saisie)));
    }

    @Override
    @Transactional
    public void finaliser(SaisieEnCours saisie, ReponseQuestionnaire fiche) {
        fiches.save(DepotsEspaceUsagerJpa.versJpa(fiche));
        enregistrer(saisie);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SaisieEnCours> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return saisies.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .map(SaisieEnCoursJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SaisieEnCours> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager, int limite) {
        return saisies.findByEtablissementAndUsagerIdOrderByModifieeADescIdentifiantAsc(
                        contexte.etablissement().code(), usager.valeur(), Limit.of(limite)).stream()
                .map(SaisieEnCoursJpa::versDomaine).toList();
    }
}
