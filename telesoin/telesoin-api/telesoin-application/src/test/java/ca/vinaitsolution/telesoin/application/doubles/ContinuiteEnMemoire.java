package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.continuite.ChargeDUnAutreModule;
import ca.vinaitsolution.telesoin.domain.continuite.DepotContinuite;
import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.PerimetreDuTransfert;
import ca.vinaitsolution.telesoin.domain.continuite.SuspensionDesServices;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.continuite.TransfertDeCharge;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Doubles en mémoire de la continuité (ADR-0044), cloisonnés à l'établissement comme les adaptateurs JDBC. */
public final class ContinuiteEnMemoire {

    private ContinuiteEnMemoire() {
    }

    public static final class Depot implements DepotContinuite {

        public final Map<UUID, SuspensionDesServices> suspensions = new LinkedHashMap<>();
        public final List<TransfertDeCharge> transferts = new ArrayList<>();

        @Override
        public void suspendre(SuspensionDesServices suspension) {
            suspensions.put(suspension.identifiant(), suspension);
        }

        @Override
        public void reprendre(SuspensionDesServices reprise) {
            suspensions.put(reprise.identifiant(), reprise);
        }

        @Override
        public Optional<SuspensionDesServices> suspension(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(suspensions.get(identifiant))
                    .filter(trouvee -> trouvee.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<SuspensionDesServices> suspensionsDe(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return suspensions.values().stream()
                    .filter(suspension -> suspension.etablissement().equals(contexte.etablissement()))
                    .filter(suspension -> suspension.usager().equals(usager))
                    .sorted(Comparator.comparing((SuspensionDesServices suspension) -> suspension.geste().le())
                            .reversed()).toList();
        }

        @Override
        public void transferer(TransfertDeCharge transfert) {
            transferts.add(transfert);
        }

        @Override
        public List<TransfertDeCharge> transferts(ContexteAutorisation contexte, Optional<IdentifiantUsager> usager) {
            return transferts.stream().filter(transfert -> transfert.etablissement().equals(contexte.etablissement()))
                    .filter(transfert -> usager.map(vise -> transfert.perimetre().usager().filter(vise::equals)
                            .isPresent() || transfert.elements().stream().anyMatch(element ->
                            element.usager().filter(vise::equals).isPresent())).orElse(true))
                    .sorted(Comparator.comparing((TransfertDeCharge transfert) -> transfert.geste().le()).reversed())
                    .toList();
        }

        @Override
        public Optional<TransfertDeCharge> transfert(ContexteAutorisation contexte, UUID identifiant) {
            return transferts.stream().filter(transfert -> transfert.etablissement().equals(contexte.etablissement()))
                    .filter(transfert -> transfert.identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public java.util.Set<UUID> rendus(ContexteAutorisation contexte) {
            return transferts.stream().filter(transfert -> transfert.etablissement().equals(contexte.etablissement()))
                    .flatMap(transfert -> transfert.retourDe().stream()).collect(java.util.stream.Collectors.toSet());
        }
    }

    /** Exécute le travail tel quel, et compte les transactions ouvertes. */
    public static final class Transaction implements TransactionUnique {

        public int ouvertes;

        @Override
        public <T> T executer(Supplier<T> travail) {
            ouvertes++;
            return travail.get();
        }
    }

    /**
     * Une charge d'un autre module, tenue en mémoire : ses éléments, ceux transférés, et si elle est offerte.
     */
    public static final class Charge implements ChargeDUnAutreModule {

        private final NatureDeCharge nature;
        public boolean offerte = true;
        public final List<ElementDeCharge> elements = new ArrayList<>();
        public final List<String> transferes = new ArrayList<>();

        public Charge(NatureDeCharge nature) {
            this.nature = nature;
        }

        @Override
        public NatureDeCharge nature() {
            return nature;
        }

        @Override
        public boolean estOfferte(ContexteAutorisation contexte) {
            return offerte;
        }

        @Override
        public List<ElementDeCharge> elements(ContexteAutorisation contexte, PerimetreDuTransfert perimetre) {
            return elements.stream().filter(element -> perimetre.usager()
                    .map(vise -> element.usager().filter(vise::equals).isPresent()).orElse(true)).toList();
        }

        @Override
        public void transferer(ContexteAutorisation contexte, ElementDeCharge element, PerimetreDuTransfert perimetre,
                               String motif) {
            transferes.add(element.libelle() + " → " + perimetre.entrant() + " : " + motif);
        }
    }
}
