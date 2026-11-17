package ca.vinaitsolution.telesoin.application.securite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.securite.DepotDetections;
import ca.vinaitsolution.telesoin.domain.securite.DepotEvenementsDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.Detection;
import ca.vinaitsolution.telesoin.domain.securite.EvenementDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.InscriptionAuRegistre;
import ca.vinaitsolution.telesoin.domain.securite.Occurrence;
import ca.vinaitsolution.telesoin.domain.securite.Qualification;
import ca.vinaitsolution.telesoin.domain.securite.RapportPostEvenement;
import ca.vinaitsolution.telesoin.domain.securite.Signalement;
import ca.vinaitsolution.telesoin.domain.securite.SourceDesSignaux;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Doubles fidèles aux ports du registre de sécurité : ajout seul, cloisonnement par établissement, et
 * relecture dans l'ordre que promet le port (le plus récemment ouvert d'abord).
 */
final class RegistreDeSecuriteEnMemoire {

    private RegistreDeSecuriteEnMemoire() {
    }

    static final class Evenements implements DepotEvenementsDeSecurite {
        private final Map<UUID, EvenementDeSecurite> contenu = new LinkedHashMap<>();

        @Override
        public List<EvenementDeSecurite> de(IdentifiantEtablissement etablissement) {
            return tous().stream().filter(evenement -> evenement.etablissement().equals(etablissement)).toList();
        }

        @Override
        public List<EvenementDeSecurite> tous() {
            return contenu.values().stream()
                    .sorted(Comparator.comparing((EvenementDeSecurite evenement) -> evenement.ouverture().signature().a())
                            .reversed())
                    .toList();
        }

        @Override
        public Optional<EvenementDeSecurite> de(IdentifiantEtablissement etablissement, UUID evenement) {
            return Optional.ofNullable(contenu.get(evenement))
                    .filter(trouve -> trouve.etablissement().equals(etablissement));
        }

        @Override
        public void ouvrir(EvenementDeSecurite evenement) {
            contenu.put(evenement.identifiant(), evenement);
        }

        @Override
        public void signaler(UUID evenement, Signalement signalement) {
            contenu.computeIfPresent(evenement, (cle, courant) -> courant.signaler(signalement));
        }

        @Override
        public void inscrire(UUID evenement, InscriptionAuRegistre inscription) {
            contenu.computeIfPresent(evenement, (cle, courant) -> courant.inscrire(inscription));
        }

        @Override
        public void rapporter(UUID evenement, RapportPostEvenement rapport) {
            contenu.computeIfPresent(evenement, (cle, courant) -> courant.rapporter(rapport));
        }
    }

    static final class Detections implements DepotDetections {
        private final Map<UUID, Detection> contenu = new LinkedHashMap<>();

        @Override
        public List<Detection> aQualifier() {
            return contenu.values().stream().filter(Detection::estAQualifier)
                    .sorted(Comparator.comparing(detection -> detection.constat().releveA())).toList();
        }

        @Override
        public List<Detection> releveesDepuis(IdentifiantEtablissement etablissement, Instant depuis) {
            return contenu.values().stream().filter(detection -> detection.etablissement().equals(etablissement))
                    .filter(detection -> detection.constat().releveA().isAfter(depuis)).toList();
        }

        @Override
        public Optional<Detection> de(IdentifiantEtablissement etablissement, UUID detection) {
            return Optional.ofNullable(contenu.get(detection))
                    .filter(trouvee -> trouvee.etablissement().equals(etablissement));
        }

        @Override
        public void proposer(Detection detection) {
            contenu.put(detection.identifiant(), detection);
        }

        @Override
        public void qualifier(UUID detection, Qualification qualification) {
            contenu.computeIfPresent(detection, (cle, courante) -> courante.qualifier(qualification));
        }
    }

    /** Les traces que relirait l'adaptateur, posées à la main par établissement. */
    static final class Signaux implements SourceDesSignaux {
        final Map<IdentifiantEtablissement, List<Occurrence>> traces = new HashMap<>();

        void ajouter(IdentifiantEtablissement etablissement, Occurrence occurrence) {
            traces.computeIfAbsent(etablissement, cle -> new ArrayList<>()).add(occurrence);
        }

        @Override
        public List<Occurrence> occurrences(IdentifiantEtablissement etablissement, Instant depuis, Instant jusqua) {
            return traces.getOrDefault(etablissement, List.of()).stream()
                    .filter(occurrence -> occurrence.a().isAfter(depuis) && !occurrence.a().isAfter(jusqua))
                    .toList();
        }
    }
}
