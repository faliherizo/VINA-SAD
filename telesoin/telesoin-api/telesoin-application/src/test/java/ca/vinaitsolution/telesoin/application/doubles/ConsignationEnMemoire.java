package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.MouvementDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plan.CiblageDuTypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.DepotCiblagesDesTypesDePlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.CorrectionDeFiche;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotCorrectionsDeFiches;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Registres de la consignation par champ d'exercice (ADR-0039, ADR-0056), en mémoire et en ajout seul. */
public final class ConsignationEnMemoire {

    private ConsignationEnMemoire() {
    }

    /** Définitions des règles, dans leur ordre : la dernière d'une règle fait foi. */
    public static final class Regles implements DepotReglesDeConsignation {

        public final List<RegleDeConsignation> definitions = new ArrayList<>();

        @Override
        public void definir(RegleDeConsignation regle) {
            definitions.add(regle);
        }

        @Override
        public Optional<RegleDeConsignation> enVigueur(IdentifiantEtablissement etablissement,
                                                       NatureDeConsignation nature, String reference) {
            return enVigueur(etablissement).stream()
                    .filter(regle -> regle.nature() == nature && regle.reference().equals(reference))
                    .findFirst();
        }

        @Override
        public List<RegleDeConsignation> enVigueur(IdentifiantEtablissement etablissement) {
            Map<String, RegleDeConsignation> dernieres = new LinkedHashMap<>();
            definitions.stream().filter(regle -> regle.etablissement().equals(etablissement))
                    .forEach(regle -> dernieres.put(regle.nature() + "/" + regle.reference(), regle));
            return List.copyOf(dernieres.values());
        }
    }

    /** Définitions des ciblages des types de plan (ADR-0056), dans leur ordre : la dernière d'un type fait foi. */
    public static final class Ciblages implements DepotCiblagesDesTypesDePlan {

        public final List<CiblageDuTypeDePlan> definitions = new ArrayList<>();

        @Override
        public void definir(CiblageDuTypeDePlan ciblage) {
            definitions.add(ciblage);
        }

        @Override
        public List<CiblageDuTypeDePlan> enVigueur(IdentifiantEtablissement etablissement) {
            Map<Object, CiblageDuTypeDePlan> derniers = new LinkedHashMap<>();
            definitions.stream().filter(ciblage -> ciblage.etablissement().equals(etablissement))
                    .forEach(ciblage -> derniers.put(ciblage.type(), ciblage));
            return List.copyOf(derniers.values());
        }
    }

    /** Registre des mouvements de champs d'exercice. */
    public static final class Champs implements DepotChampsDExercice {

        public final List<MouvementDExercice> mouvements = new ArrayList<>();

        @Override
        public void inscrire(MouvementDExercice mouvement) {
            mouvements.add(mouvement);
        }

        @Override
        public List<MouvementDExercice> mouvements(IdentifiantEtablissement etablissement, String compte) {
            return mouvements.stream()
                    .filter(mouvement -> mouvement.etablissement().equals(etablissement))
                    .filter(mouvement -> mouvement.compte().equals(compte))
                    .toList();
        }
    }

    /** Corrections de fiches de formulaire. */
    public static final class Corrections implements DepotCorrectionsDeFiches {

        public final List<CorrectionDeFiche> contenu = new ArrayList<>();

        @Override
        public void consigner(CorrectionDeFiche correction) {
            contenu.add(correction);
        }

        @Override
        public List<CorrectionDeFiche> correctionsDe(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return contenu.stream()
                    .filter(correction -> correction.etablissement().equals(contexte.etablissement()))
                    .filter(correction -> correction.usager().equals(usager))
                    .toList();
        }
    }
}
