package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Port de lecture des plans d'intervention, offert aux partenaires (addenda 1, Q18; ADR-0178) : le module des
 * partenaires ne lit ni les tables ni les agrégats des plans. Seuls des identifiants et des textes passent.
 *
 * <p>Deux sortes de lecture. Celles de l'équipe ({@link #aGerer}, {@link #aConsulter}) passent par les droits de la
 * personne sur les plans — permission et portée sur l'usager — et refusent sinon. Celles du portail
 * ({@link #decrit}, {@link #enVigueur}) ne supposent aucun droit de la personne sur le dossier : seul le cas
 * d'utilisation des partenaires les appelle, après avoir vérifié l'accès accordé, le compte rattaché, les règles du
 * type et le consentement de l'usager.
 */
public interface PlansPourLesPartenaires {

    /**
     * Un plan, tel qu'on le nomme.
     *
     * @param admetDesPartenaires vrai si le type du plan engage des partenaires hors de l'établissement — l'attribut
     *                            « intersectoriel » du type, que l'établissement règle (PSI semé ainsi)
     */
    record PlanDecrit(UUID plan, IdentifiantUsager usager, String type, String titre, boolean admetDesPartenaires) {
    }

    /** Qui porte un élément : chacun en clair, et les partenaires nommés par le plan, à part. */
    record Porteurs(List<String> responsables, List<String> partenaires) {

        public Porteurs {
            responsables = List.copyOf(Objects.requireNonNullElse(responsables, List.of()));
            partenaires = List.copyOf(Objects.requireNonNullElse(partenaires, List.of()));
        }
    }

    /** Où en est un élément : son échéance, son état en clair et le résultat attendu. */
    record Avancement(Optional<LocalDate> echeance, String etat, Optional<String> resultatAttendu) {
    }

    /** Un élément de la version en vigueur, en lecture seule. */
    record ElementDuContenu(UUID cle, String problematique, String objectif, String moyens, Porteurs porteurs,
                            Avancement avancement) {

        /** Vrai si le plan nomme ce partenaire parmi les responsables de l'élément, sans égard à la casse. */
        public boolean concerne(String nomDuPartenaire) {
            String nom = nomDuPartenaire.strip();
            return porteurs.partenaires().stream().anyMatch(partenaire -> partenaire.strip().equalsIgnoreCase(nom));
        }
    }

    /** La version en vigueur d'un plan : son numéro, sa date d'entrée en vigueur et ses éléments. */
    record ContenuDuPlan(PlanDecrit plan, int version, LocalDate enVigueurLe, List<ElementDuContenu> elements) {

        public ContenuDuPlan {
            elements = List.copyOf(elements);
        }
    }

    /** Le plan de cet usager, si la personne peut le rédiger; refus si elle n'en a pas le droit. */
    Optional<PlanDecrit> aGerer(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan);

    /** Le plan de cet usager, si la personne peut le consulter; refus si elle n'en a pas le droit. */
    Optional<PlanDecrit> aConsulter(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan);

    /**
     * Vrai si la personne peut consulter les plans de cet usager — la garde de la rubrique des plans au dossier, sans
     * rien lire ni refuser.
     */
    boolean plansLisibles(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** Pour le portail, après vérification de l'accès : le plan de cet usager dans l'établissement du contexte. */
    Optional<PlanDecrit> decrit(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan);

    /** Pour le portail, après vérification de l'accès : la version du plan en vigueur aujourd'hui, s'il en a une. */
    Optional<ContenuDuPlan> enVigueur(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan);
}
