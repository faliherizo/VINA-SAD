package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.ModificationAAviser;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Une famille de gestes de l'établissement dont le partenaire est avisé (critère 8.6, US-617, ADR-0218) : chaque
 * source relit, du module qui les garde en ajout seul, les faits qui touchent ce qui est confié au partenaire. Une
 * famille nouvelle s'ajoute en inscrivant une source de plus, sans toucher à celles qui existent ni au fil.
 *
 * <p>Une source ne lit que par le suivi qu'on lui remet — les mandats du partenaire, sa clé — et ne rend que des
 * modifications qui le nomment : le fil refuse toute autre ({@code AvisEtrangerAuPartenaire}).
 */
@FunctionalInterface
public interface SourceDesAvis {

    /**
     * Ce qu'une source sait du partenaire à aviser.
     *
     * @param partenaire   le partenaire du portail
     * @param mandats      ses mandats en cours dont l'usager admet le partage avec les partenaires — les seuls dont
     *                     une modification s'avise
     * @param partageAdmis vrai si cet usager admet le partage avec les partenaires (ADR-0028)
     * @param horloge      le calendrier de l'établissement
     */
    record SuiviDuPartenaire(UUID partenaire, List<Mandat> mandats, Predicate<IdentifiantUsager> partageAdmis,
                             Clock horloge) {

        public SuiviDuPartenaire {
            Objects.requireNonNull(partenaire, "partenaire");
            mandats = List.copyOf(mandats);
            Objects.requireNonNull(partageAdmis, "partageAdmis");
            Objects.requireNonNull(horloge, "horloge");
        }

        /** Les identifiants des mandats suivis. */
        public List<UUID> identifiants() {
            return mandats.stream().map(Mandat::identifiant).toList();
        }
    }

    List<ModificationAAviser> modifications(ContexteAutorisation contexte, SuiviDuPartenaire suivi);
}
