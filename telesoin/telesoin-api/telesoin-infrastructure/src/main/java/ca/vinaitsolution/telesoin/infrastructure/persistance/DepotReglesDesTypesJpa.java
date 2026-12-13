package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotReglesDesTypes;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.PlageDAcces;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.RenseignementDuDossier;
import ca.vinaitsolution.telesoin.domain.partenaire.SecondFacteurExige;
import ca.vinaitsolution.telesoin.domain.partenaire.VersionDesReglesDuType;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les versions des règles par type de prestataire (critère 8.3; ADR-0141, Liquibase 191; ADR-0229), en ajout seul.
 * Les règles d'une version sont figées en JSON trié : elles se relisent telles qu'elles ont été publiées. Un numéro
 * déjà publié n'est pas réécrit : la publication rend faux, ou, si l'autre publication est simultanée et que la clé
 * primaire la départage, le même refus que l'application oppose à une publication devancée.
 */
@Repository
public class DepotReglesDesTypesJpa implements DepotReglesDesTypes {

    private final ReglesDesTypesRepository publiees;
    private final ObjectMapper json;

    public DepotReglesDesTypesJpa(ReglesDesTypesRepository publiees, ObjectMapper json) {
        this.publiees = publiees;
        this.json = json;
    }

    /** Une plage telle que le JSON la fige. */
    record PlageFigee(List<String> jours, String debut, String fin) {
    }

    /**
     * Les règles telles que le JSON les fige : listes triées, limites nulles quand il n'y en a pas.
     *
     * <p>Les versions publiées avant US-624 portent {@code secondFacteurExige} (vrai ou faux) et aucun
     * {@code secondFacteur} : elles se relisent avec le facteur de la plateforme, puisque tout compte de partenaire en
     * exige un désormais (ADR-0234). Leur texte reste tel qu'il a été publié; la migration 350 a publié par-dessus
     * une version qui le dit pour chaque type qui n'en exigeait aucun.
     */
    @JsonIgnoreProperties("secondFacteurExige")
    record ReglesFigees(List<String> fonctions, List<String> renseignements, List<String> piecesVisibles,
                        List<String> piecesDeposables, Integer dureeMaximaleDuMandat, String secondFacteur,
                        List<PlageFigee> plages, Integer comptesMaximum, boolean approbationDesServicesDeclares) {
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VersionDesReglesDuType> enVigueur(ContexteAutorisation contexte, IdentifiantValeur type) {
        return versions(contexte, type).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<VersionDesReglesDuType> enVigueurDeLEtablissement(ContexteAutorisation contexte) {
        return publiees.enVigueur(contexte.etablissement().code()).stream().map(this::lire).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<VersionDesReglesDuType> versions(ContexteAutorisation contexte, IdentifiantValeur type) {
        return publiees.findByEtablissementAndTypeOrderByVersionDesc(contexte.etablissement().code(), type.valeur())
                .stream().map(this::lire).toList();
    }

    @Override
    @Transactional
    public boolean publier(VersionDesReglesDuType version) {
        ReglesDuTypeJpa ligne = ReglesDuTypeJpa.de(version, figer(version.regles()));
        if (publiees.existsById(ligne.getId())) {
            return false;
        }
        try {
            publiees.saveAndFlush(ligne);
            return true;
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw new RegleMetierViolee("refus.application.partenaire.regles-du-type-publiees-entre-temps",
                    "Une autre version des règles de ce type vient d'être publiée : rechargez.");
        }
    }

    String figer(ReglesDuTypeDePartenaire regles) {
        try {
            return json.writeValueAsString(new ReglesFigees(noms(regles.fonctions()), noms(regles.renseignements()),
                    ids(regles.piecesVisibles()), ids(regles.piecesDeposables()),
                    regles.dureeMaximaleDuMandat().orElse(null), regles.secondFacteur().name(),
                    regles.plages().stream().map(plage -> new PlageFigee(noms(plage.jours()), plage.debut().toString(),
                            plage.fin().toString())).toList(),
                    regles.comptesMaximum().orElse(null), regles.approbationDesServicesDeclares()));
        } catch (JsonProcessingException impossible) {
            throw new IllegalStateException("Règles d'un type non sérialisables.", impossible);
        }
    }

    ReglesDuTypeDePartenaire degeler(String texte) {
        try {
            ReglesFigees figees = json.readValue(texte, ReglesFigees.class);
            return new ReglesDuTypeDePartenaire(
                    enums(figees.fonctions(), FonctionDuPortail.class),
                    enums(figees.renseignements(), RenseignementDuDossier.class),
                    valeurs(figees.piecesVisibles()), valeurs(figees.piecesDeposables()),
                    Optional.ofNullable(figees.dureeMaximaleDuMandat()),
                    Optional.ofNullable(figees.secondFacteur()).map(SecondFacteurExige::valueOf).orElse(null),
                    Optional.ofNullable(figees.plages()).orElse(List.of()).stream()
                            .map(plage -> new PlageDAcces(enums(plage.jours(), DayOfWeek.class),
                                    LocalTime.parse(plage.debut()), LocalTime.parse(plage.fin()))).toList(),
                    Optional.ofNullable(figees.comptesMaximum()), figees.approbationDesServicesDeclares());
        } catch (JsonProcessingException illisible) {
            throw new IllegalStateException("Règles d'un type illisibles en base.", illisible);
        }
    }

    private VersionDesReglesDuType lire(ReglesDuTypeJpa ligne) {
        return ligne.versDomaine(this::degeler);
    }

    private static <E extends Enum<E>> List<String> noms(Collection<E> valeurs) {
        return valeurs.stream().sorted().map(Enum::name).toList();
    }

    private static List<String> ids(Collection<IdentifiantValeur> valeurs) {
        return valeurs.stream().map(valeur -> valeur.valeur().toString()).sorted().toList();
    }

    private static <E extends Enum<E>> Set<E> enums(List<String> noms, Class<E> type) {
        return Optional.ofNullable(noms).orElse(List.of()).stream().map(nom -> Enum.valueOf(type, nom))
                .collect(Collectors.toSet());
    }

    private static Set<IdentifiantValeur> valeurs(List<String> ids) {
        return Optional.ofNullable(ids).orElse(List.of()).stream().map(id -> new IdentifiantValeur(UUID.fromString(id)))
                .collect(Collectors.toSet());
    }
}
