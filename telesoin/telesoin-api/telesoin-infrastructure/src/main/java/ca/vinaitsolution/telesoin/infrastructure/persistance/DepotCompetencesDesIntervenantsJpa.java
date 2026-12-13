package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.DepotCompetencesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des compétences reconnues aux intervenants (critère 5.3, Liquibase 086), avec leur date de validité
 * (US-582, Liquibase 226; ADR-0229). Le retrait efface la ligne, et un renouvellement en réécrit la date : le journal
 * d'utilisation garde qui l'a reconnue, renouvelée ou retirée, et quand.
 */
@Repository
public class DepotCompetencesDesIntervenantsJpa implements DepotCompetencesDesIntervenants {

    private final CompetencesDesIntervenantsRepository competences;

    public DepotCompetencesDesIntervenantsJpa(CompetencesDesIntervenantsRepository competences) {
        this.competences = competences;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompetenceDIntervenant> de(ContexteAutorisation contexte, String intervenant) {
        return competences.findByEtablissementAndIntervenantOrderByAttribueeAAscCompetenceAsc(
                contexte.etablissement().code(), intervenant).stream().map(CompetenceDIntervenantJpa::versDomaine)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<CompetenceDIntervenant>> reconnuesDeChacun(ContexteAutorisation contexte,
                                                                      Collection<String> intervenants) {
        Map<String, List<CompetenceDIntervenant>> resultat = new TreeMap<>();
        intervenants.forEach(intervenant -> resultat.put(intervenant, new ArrayList<>()));
        if (intervenants.isEmpty()) {
            return resultat;
        }
        competences.findByEtablissementAndIntervenantInOrderByAttribueeAAscCompetenceAsc(
                contexte.etablissement().code(), intervenants)
                .forEach(ligne -> resultat.get(ligne.intervenant()).add(ligne.versDomaine()));
        return resultat;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompetenceDIntervenant> echeantAuPlusTard(ContexteAutorisation contexte, LocalDate limite) {
        return competences.findByEtablissementAndValideJusquauLessThanEqualOrderByValideJusquauAscIntervenantAsc(
                contexte.etablissement().code(), limite).stream().map(CompetenceDIntervenantJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void attribuer(CompetenceDIntervenant competence) {
        competences.findByEtablissementAndIntervenantAndCompetence(competence.etablissement().code(),
                        competence.intervenant(), competence.competence().valeur())
                .ifPresentOrElse(reconnue -> reconnue.renouveler(competence.valideJusquau()),
                        () -> competences.save(CompetenceDIntervenantJpa.de(UUID.randomUUID(), competence)));
    }

    @Override
    @Transactional
    public boolean retirer(ContexteAutorisation contexte, String intervenant, IdentifiantValeur competence) {
        Optional<CompetenceDIntervenantJpa> reconnue = competences.findByEtablissementAndIntervenantAndCompetence(
                contexte.etablissement().code(), intervenant, competence.valeur());
        if (reconnue.isEmpty()) {
            return false;
        }
        competences.delete(reconnue.get());
        return true;
    }
}
