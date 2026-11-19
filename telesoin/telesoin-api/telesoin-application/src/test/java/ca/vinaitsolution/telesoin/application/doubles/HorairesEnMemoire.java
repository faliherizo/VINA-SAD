package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.horaire.Absence;
import ca.vinaitsolution.telesoin.domain.horaire.DepotAbsences;
import ca.vinaitsolution.telesoin.domain.horaire.DepotExceptionsDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.DepotHorairesTypes;
import ca.vinaitsolution.telesoin.domain.horaire.ExceptionDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Doubles en mémoire des dépôts d'horaires (ADR-0033), cloisonnés par établissement comme les adaptateurs
 * JDBC, et fidèles à leur contrat : une version d'horaire ne se remplace pas, une exception ou une absence
 * ne reçoit que son annulation.
 */
public final class HorairesEnMemoire {

    private HorairesEnMemoire() {
    }

    public static final class Horaires implements DepotHorairesTypes {

        private final List<HoraireType> versions = new ArrayList<>();

        @Override
        public void ajouter(HoraireType version) {
            boolean doublon = versions.stream().anyMatch(existante -> existante.etablissement()
                    .equals(version.etablissement()) && existante.intervenant().equals(version.intervenant())
                    && existante.version() == version.version());
            if (doublon) {
                throw new IllegalStateException("Version déjà inscrite : " + version.version());
            }
            versions.add(version);
        }

        @Override
        public List<HoraireType> versionsDe(ContexteAutorisation contexte, String intervenant) {
            return versionsDe(contexte, List.of(intervenant)).getOrDefault(intervenant, List.of());
        }

        @Override
        public Map<String, List<HoraireType>> versionsDe(ContexteAutorisation contexte, Collection<String> intervenants) {
            return versions.stream().filter(version -> version.etablissement().equals(contexte.etablissement())
                            && intervenants.contains(version.intervenant()))
                    .sorted(Comparator.comparingInt(HoraireType::version))
                    .collect(Collectors.groupingBy(HoraireType::intervenant, LinkedHashMap::new, Collectors.toList()));
        }
    }

    public static final class Exceptions implements DepotExceptionsDHoraire {

        private final Map<UUID, ExceptionDHoraire> exceptions = new LinkedHashMap<>();

        @Override
        public void enregistrer(ExceptionDHoraire exception) {
            ExceptionDHoraire existante = exceptions.get(exception.identifiant());
            if (existante != null && !existante.estActive()) {
                return;
            }
            exceptions.put(exception.identifiant(), exception);
        }

        @Override
        public Optional<ExceptionDHoraire> exception(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(exceptions.get(identifiant))
                    .filter(exception -> exception.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<ExceptionDHoraire> entre(ContexteAutorisation contexte, Collection<String> intervenants,
                                             LocalDate du, LocalDate au) {
            return exceptions.values().stream()
                    .filter(exception -> exception.etablissement().equals(contexte.etablissement())
                            && intervenants.contains(exception.intervenant()) && !exception.date().isBefore(du)
                            && !exception.date().isAfter(au))
                    .sorted(Comparator.comparing(ExceptionDHoraire::date)).toList();
        }
    }

    public static final class Absences implements DepotAbsences {

        private final Map<UUID, Absence> absences = new LinkedHashMap<>();

        @Override
        public void enregistrer(Absence absence) {
            Absence existante = absences.get(absence.identifiant());
            if (existante != null && !existante.estActive()) {
                return;
            }
            absences.put(absence.identifiant(), absence);
        }

        @Override
        public Optional<Absence> absence(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(absences.get(identifiant))
                    .filter(absence -> absence.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<Absence> sur(ContexteAutorisation contexte, Collection<String> intervenants, Intervalle periode) {
            return absences.values().stream()
                    .filter(absence -> absence.etablissement().equals(contexte.etablissement())
                            && intervenants.contains(absence.intervenant()) && absence.periode().chevauche(periode))
                    .sorted(Comparator.comparing(absence -> absence.periode().debut())).toList();
        }
    }
}
