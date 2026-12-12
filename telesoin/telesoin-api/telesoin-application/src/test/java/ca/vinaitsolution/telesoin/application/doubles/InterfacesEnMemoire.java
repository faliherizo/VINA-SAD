package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.interfacage.BilanDeFlux;
import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.CompteurDesInterfaces;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotChangementsDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Doubles en mémoire du moteur d'interface et des changements de situation (ADR-0063). */
public final class InterfacesEnMemoire {

    private InterfacesEnMemoire() {
    }

    /** Le journal des messages; {@code enPanne} simule un journal indisponible, {@code course} une course perdue. */
    public static final class Messages implements DepotMessagesDInterface {

        public final Map<UUID, MessageDInterface> messages = new LinkedHashMap<>();
        public final Map<UUID, byte[]> contenus = new LinkedHashMap<>();
        public boolean enPanne;
        public boolean course;

        @Override
        public Optional<MessageDInterface> parProvenance(ContexteAutorisation contexte, String flux, String source,
                                                         String identifiantDeMessage) {
            return messages.values().stream().filter(message -> message.etablissement().equals(contexte.etablissement())
                    && message.flux().equals(flux) && message.provenance().source().equals(source)
                    && message.provenance().identifiantDeMessage().equals(identifiantDeMessage)).findFirst();
        }

        @Override
        public Optional<MessageDInterface> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(messages.get(identifiant));
        }

        @Override
        public boolean consigner(MessageDInterface message, byte[] contenuChiffre) {
            if (enPanne) {
                throw new IllegalStateException("Journal indisponible.");
            }
            if (course) {
                return false;
            }
            messages.put(message.identifiant(), message);
            contenus.put(message.identifiant(), contenuChiffre);
            return true;
        }

        @Override
        public void ajouter(MessageDInterface message) {
            messages.put(message.identifiant(), message);
        }

        @Override
        public byte[] contenu(ContexteAutorisation contexte, UUID identifiant) {
            return contenus.get(identifiant);
        }

        @Override
        public List<MessageDInterface> rechercher(ContexteAutorisation contexte, Recherche recherche) {
            return messages.values().stream()
                    .filter(message -> message.etablissement().equals(contexte.etablissement()))
                    .filter(message -> recherche.flux().map(message.flux()::equals).orElse(true))
                    .filter(message -> recherche.statut().map(statut -> message.statut() == statut).orElse(true))
                    .filter(message -> !message.recuLe().isBefore(recherche.du())
                            && !message.recuLe().isAfter(recherche.au()))
                    .sorted(Comparator.comparing(MessageDInterface::recuLe).reversed()).limit(recherche.limite())
                    .toList();
        }

        @Override
        public List<BilanDeFlux> bilan(ContexteAutorisation contexte, Instant du, Instant au) {
            Map<String, List<MessageDInterface>> parFlux = rechercher(contexte, new Recherche(Optional.empty(),
                    Optional.empty(), du, au, Integer.MAX_VALUE)).stream()
                    .collect(Collectors.groupingBy(MessageDInterface::flux, LinkedHashMap::new, Collectors.toList()));
            return parFlux.entrySet().stream().map(entree -> bilan(entree.getKey(), entree.getValue())).toList();
        }

        private static BilanDeFlux bilan(String flux, List<MessageDInterface> lus) {
            List<Long> delais = lus.stream().flatMap(message -> message.delai().stream()).map(Duration::toMillis)
                    .toList();
            return new BilanDeFlux(flux, lus.getFirst().direction(), lus.size(), compte(lus, StatutDeMessage.TRAITE),
                    compte(lus, StatutDeMessage.EN_ERREUR), compte(lus, StatutDeMessage.REJETE),
                    lus.stream().mapToLong(MessageDInterface::doublons).sum(),
                    lus.stream().mapToLong(MessageDInterface::reprises).sum(),
                    delais.isEmpty() ? Optional.empty()
                            : Optional.of(delais.stream().mapToLong(Long::longValue).sum() / delais.size()),
                    delais.stream().max(Long::compare),
                    lus.stream().map(MessageDInterface::recuLe).max(Instant::compareTo));
        }

        private static long compte(List<MessageDInterface> lus, StatutDeMessage statut) {
            return lus.stream().filter(message -> message.statut() == statut).count();
        }
    }

    /** Un chiffrement d'essai réversible, qui marque le contenu et vérifie l'établissement. */
    public static final class Chiffrement implements ChiffrementDesDonnees {

        private static final byte[] MARQUE = "chiffre:".getBytes(java.nio.charset.StandardCharsets.UTF_8);

        @Override
        public byte[] chiffrer(IdentifiantEtablissement etablissement, byte[] clair) {
            byte[] chiffre = Arrays.copyOf(MARQUE, MARQUE.length + clair.length);
            System.arraycopy(clair, 0, chiffre, MARQUE.length, clair.length);
            return chiffre;
        }

        @Override
        public byte[] dechiffrer(IdentifiantEtablissement etablissement, byte[] chiffre) {
            return Arrays.copyOfRange(chiffre, MARQUE.length, chiffre.length);
        }
    }

    /** Ce que la supervision a compté. */
    public static final class Compteur implements CompteurDesInterfaces {

        public final List<String> comptes = new ArrayList<>();

        @Override
        public void compter(String flux, StatutDeMessage statut) {
            comptes.add(flux + ":" + statut);
        }

        @Override
        public void indisponible(String flux, RuntimeException cause) {
            comptes.add(flux + ":INDISPONIBLE");
        }

        @Override
        public void panne(String flux, RuntimeException panne) {
            comptes.add(flux + ":PANNE:" + panne.getClass().getSimpleName());
        }
    }

    public static final class Changements implements DepotChangementsDeSituation {

        public final Map<UUID, ChangementDeSituation> changements = new LinkedHashMap<>();

        @Override
        public void signaler(ChangementDeSituation changement) {
            changements.put(changement.identifiant(), changement);
        }

        @Override
        public void decider(ChangementDeSituation decide) {
            changements.put(decide.identifiant(), decide);
        }

        @Override
        public void annuler(ChangementDeSituation annule) {
            changements.put(annule.identifiant(), annule);
        }

        @Override
        public void prendreActe(ChangementDeSituation pris) {
            changements.put(pris.identifiant(), pris);
        }

        @Override
        public List<ChangementDeSituation> annulables(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                      String source, String evenement) {
            return changements.values().stream().filter(changement -> changement.usager().equals(usager)
                            && changement.signalement().source().equals(source)
                            && changement.signalement().evenement().equals(evenement)
                            && changement.annulation().isEmpty())
                    .sorted(Comparator.comparing((ChangementDeSituation changement) ->
                            changement.signalement().le()).reversed()).toList();
        }

        @Override
        public Optional<ChangementDeSituation> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(changements.get(identifiant))
                    .filter(changement -> changement.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<ChangementDeSituation> recents(ContexteAutorisation contexte, boolean aDeciderSeulement,
                                                   int limite) {
            return changements.values().stream()
                    .filter(changement -> changement.etablissement().equals(contexte.etablissement()))
                    .filter(changement -> !aDeciderSeulement || changement.estADecider()).limit(limite).toList();
        }
    }

    public static final class Doublons implements DepotDoublonsDUsagers {

        public final Map<UUID, DoublonDUsagers> doublons = new LinkedHashMap<>();

        @Override
        public void signaler(DoublonDUsagers doublon) {
            doublons.put(doublon.identifiant(), doublon);
        }

        @Override
        public void decider(DoublonDUsagers doublon) {
            doublons.put(doublon.identifiant(), doublon);
        }

        @Override
        public Optional<DoublonDUsagers> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(doublons.get(identifiant))
                    .filter(doublon -> doublon.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<DoublonDUsagers> entre(ContexteAutorisation contexte, IdentifiantUsager un, IdentifiantUsager autre) {
            return doublons.values().stream().filter(doublon -> doublon.concerne(un, autre)).toList();
        }

        @Override
        public List<DoublonDUsagers> quiNomment(ContexteAutorisation contexte, IdentifiantUsager dossier) {
            return doublons.values().stream()
                    .filter(doublon -> doublon.etablissement().equals(contexte.etablissement()))
                    .filter(doublon -> doublon.conserve().equals(dossier) || doublon.verse().equals(dossier)).toList();
        }

        @Override
        public List<DoublonDUsagers> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite) {
            return doublons.values().stream()
                    .filter(doublon -> !aDeciderSeulement || doublon.etat() == DoublonDUsagers.Etat.PROPOSE)
                    .limit(limite).toList();
        }
    }
}
