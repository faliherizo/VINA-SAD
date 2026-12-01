package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotAdministrationsDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotObservationsDeLaMedication;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Les administrations et le suivi de la médication en mémoire (ADR-0176), tenus au même contrat que l'adaptateur
 * JDBC : en ajout seul, une prise documentée et une consignation corrigée une seule fois, avec le même refus.
 */
public final class MedicationEnSadEnMemoire {

    private MedicationEnSadEnMemoire() {
    }

    /** Les administrations consignées. */
    public static final class Administrations implements DepotAdministrationsDeMedicament {

        public final List<AdministrationDeMedicament> contenu = new ArrayList<>();

        @Override
        public void consigner(AdministrationDeMedicament administration) {
            boolean dejaLiee = contenu.stream().anyMatch(autre -> deja(autre.realise(), administration.realise())
                    || deja(autre.addendum().map(addendum -> addendum.corrige()),
                    administration.addendum().map(addendum -> addendum.corrige())));
            if (dejaLiee) {
                throw new RegleMetierViolee("refus.domaine.sante.administration-deja-liee",
                        "Cette prise est déjà documentée, ou cette administration déjà corrigée : relisez le dossier.");
            }
            contenu.add(administration);
        }

        @Override
        public List<AdministrationDeMedicament> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return contenu.stream().filter(administration -> administration.visee().usager().equals(usager))
                    .filter(administration -> administration.visee().etablissement()
                            .equals(contexte.etablissement())).toList();
        }
    }

    /** Le suivi infirmier consigné. */
    public static final class Observations implements DepotObservationsDeLaMedication {

        public final List<ObservationDeLaMedication> contenu = new ArrayList<>();

        @Override
        public void consigner(ObservationDeLaMedication observation) {
            boolean dejaCorrigee = contenu.stream().anyMatch(autre -> deja(
                    autre.addendum().map(addendum -> addendum.corrige()),
                    observation.addendum().map(addendum -> addendum.corrige())));
            if (dejaCorrigee) {
                throw new RegleMetierViolee("refus.domaine.sante.suivi-medication-deja-corrige",
                        "Ce suivi est déjà corrigé : corrigez l'addendum le plus récent.");
            }
            contenu.add(observation);
        }

        @Override
        public List<ObservationDeLaMedication> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return contenu.stream().filter(observation -> observation.sujet().usager().equals(usager))
                    .filter(observation -> observation.sujet().etablissement().equals(contexte.etablissement()))
                    .toList();
        }
    }

    private static <T> boolean deja(Optional<T> existant, Optional<T> nouveau) {
        return existant.isPresent() && existant.equals(nouveau);
    }
}
