package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.charge.ActiviteDeTravail;
import ca.vinaitsolution.telesoin.domain.charge.ActivitesDeTravail;
import ca.vinaitsolution.telesoin.domain.charge.AttributionDeCas;
import ca.vinaitsolution.telesoin.domain.charge.DepotAttributionsDeCas;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Doubles en mémoire des ports des charges (ADR-0045), fidèles au contrat : rien ne se réécrit, tout est cloisonné. */
public final class ChargesEnMemoire {

    private ChargesEnMemoire() {
    }

    /** Les attributions, et leur fin ajoutée une fois. */
    public static final class Attributions implements DepotAttributionsDeCas {

        private final Map<UUID, AttributionDeCas> lignes = new LinkedHashMap<>();

        @Override
        public void attribuer(AttributionDeCas attribution) {
            if (lignes.containsKey(attribution.identifiant()) || attribution.fin().isPresent()) {
                throw new IllegalStateException("Une attribution s'enregistre une fois, encore active.");
            }
            lignes.put(attribution.identifiant(), attribution);
        }

        @Override
        public void terminer(AttributionDeCas terminee) {
            AttributionDeCas avant = lignes.get(terminee.identifiant());
            if (avant == null || avant.fin().isPresent() || terminee.fin().isEmpty()) {
                throw new IllegalStateException("Une fin s'ajoute une fois, à une attribution enregistrée.");
            }
            lignes.put(terminee.identifiant(), terminee);
        }

        @Override
        public Optional<AttributionDeCas> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(lignes.get(identifiant)).filter(ici(contexte.etablissement())::test);
        }

        @Override
        public List<AttributionDeCas> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return lignes.values().stream().filter(ici(contexte.etablissement()))
                    .filter(attribution -> attribution.usager().equals(usager))
                    .sorted(Comparator.comparing(AttributionDeCas::debut)).toList();
        }

        @Override
        public List<AttributionDeCas> activesLe(ContexteAutorisation contexte, LocalDate jour) {
            return lignes.values().stream().filter(ici(contexte.etablissement()))
                    .filter(attribution -> attribution.estActiveLe(jour)).toList();
        }

        /** Une attribution d'un autre établissement, comme une base partagée en contiendrait. */
        public void ailleurs(AttributionDeCas attribution) {
            lignes.put(attribution.identifiant(), attribution);
        }

        private static java.util.function.Predicate<AttributionDeCas> ici(IdentifiantEtablissement etablissement) {
            return attribution -> attribution.etablissement().equals(etablissement);
        }
    }

    /** Les activités livrées par la planification et les services rendus, telles que le port les livrerait. */
    public static final class Activites implements ActivitesDeTravail {

        private final List<ActiviteDeTravail> activites = new ArrayList<>();
        private Intervalle derniere;

        public Activites prevoir(ActiviteDeTravail activite) {
            activites.add(activite);
            return this;
        }

        public Intervalle dernierePeriode() {
            return derniere;
        }

        @Override
        public List<ActiviteDeTravail> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe,
                                                 Set<String> membres, Intervalle periode) {
            derniere = periode;
            return activites.stream().filter(activite -> activite.equipe().equals(equipe)
                    || activite.intervenants().stream().anyMatch(membres::contains)).toList();
        }
    }
}
