package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.interfacage.BilanDeFlux;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Le tableau de suivi des interfaces (critère 19.12, ADR-0063) : par flux, les volumes, succès, erreurs, rejets,
 * doublons, reprises et délais, les alertes qui en découlent, puis chaque message, ses traitements et leur diagnostic;
 * la reprise d'un message non traité, et — sous une permission à part, journalisée — la lecture de son contenu, qui
 * nomme des usagers.
 */
public class SuivreLesInterfaces {

    static final String SUIVRE = "interfaces.suivi.consulter";
    static final String REPRENDRE = "interfaces.messages.reprendre";
    static final String LIRE = "interfaces.messages.lire";
    static final int JOURS_MAXIMUM = 31;
    static final int LIMITE = 200;

    private final Sources sources;
    private final MoteurHl7 moteur;
    private final Clock horloge;

    /**
     * Le journal, le chiffrement de son contenu, les flux déclarés à l'installation, et le silence admis de chaque
     * établissement, en heures, au-delà duquel un flux sans message alerte.
     */
    public record Sources(DepotMessagesDInterface depot, ChiffrementDesDonnees chiffrement, List<FluxHl7> flux,
                          Function<IdentifiantEtablissement, Long> silenceAdmis, Map<String, RepriseSortante> sortants) {

        public Sources {
            flux = List.copyOf(flux);
            sortants = sortants == null ? Map.of() : Map.copyOf(sortants);
        }
    }

    /** La reprise d'un message sortant par le flux qui l'émet : un lot redéposé à l'identique (ADR-0064). */
    @FunctionalInterface
    public interface RepriseSortante {
        MessageDInterface reprendre(MessageDInterface message, String par);
    }

    public SuivreLesInterfaces(Sources sources, MoteurHl7 moteur, Clock horloge) {
        this.sources = sources;
        this.moteur = moteur;
        this.horloge = horloge;
    }

    /** Un flux au tableau : son bilan, les sources qui y écrivent, son dernier message. */
    public record VueFlux(String code, String direction, List<String> sources, long recus, long traites, long enErreur,
                          long rejetes, long doublons, long reprises, Long delaiMoyenMs, Long delaiMaximalMs,
                          String dernierRecu) {
    }

    /** Une alerte exploitable : le flux, sa nature (ERREURS, REJETS, SILENCE) et ce qu'il faut faire. */
    public record VueAlerte(String flux, String nature, String texte) {
    }

    public record VueTableau(String du, String au, List<VueFlux> flux, List<VueAlerte> alertes) {
    }

    /** Un message au journal, sans son contenu. */
    public record VueMessage(String identifiant, String flux, String direction, String source, String type,
                             String identifiantDeMessage, String version, String recuLe, String dateDuMessage,
                             String statut, String libelleStatut, String accuse, String codeDErreur,
                             String description, long doublons, long reprises, Long delaiMs, boolean peutEtreRepris) {
    }

    /** Un traitement du message : ce qui s'est passé, l'accusé rendu, le diagnostic, qui et quand. */
    public record VueTraitement(String statut, String libelleStatut, String accuse, String codeDErreur,
                                String libelleDErreur, String segment, String description, String par, String le) {
    }

    public record VueDetail(VueMessage message, List<VueTraitement> traitements) {
    }

    /** Le contenu du message, segment par segment, tel qu'il a été reçu. */
    public record VueContenu(String identifiant, List<String> segments) {
    }

    public VueTableau tableau(ContexteAutorisation contexte, int jours) {
        contexte.exigerPermission(SUIVRE, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        Instant au = horloge.instant();
        Instant du = au.minus(Duration.ofDays(bornes(jours)));
        Map<String, BilanDeFlux> bilans = sources.depot().bilan(contexte, du, au).stream()
                .collect(Collectors.toMap(BilanDeFlux::flux, bilan -> bilan, (premier, second) -> premier));
        List<VueFlux> flux = new ArrayList<>();
        List<VueAlerte> alertes = new ArrayList<>();
        long silence = sources.silenceAdmis().apply(contexte.etablissement());
        for (FluxHl7 declare : declares(contexte)) {
            BilanDeFlux bilan = bilans.getOrDefault(declare.code(), vide(declare.code()));
            flux.add(vue(declare.code(), declare.sourcesAutorisees().stream().sorted().toList(), bilan));
            alertes.addAll(alertes(declare.code(), bilan, au, silence));
        }
        // Les flux sortants (I-CLSC) n'ont pas de sources déclarées : leur silence n'est pas une anomalie.
        bilans.values().stream().filter(bilan -> bilan.direction() == DirectionDeMessage.SORTANT
                || sources.sortants().containsKey(bilan.flux())).forEach(bilan -> {
            flux.add(vue(bilan.flux(), List.of(MoteurHl7.APPLICATION), bilan));
            alertes.addAll(alertes(bilan.flux(), bilan, au, Long.MAX_VALUE));
        });
        return new VueTableau(du.toString(), au.toString(), flux, alertes);
    }

    public List<VueMessage> messages(ContexteAutorisation contexte, String flux, StatutDeMessage statut, int jours) {
        contexte.exigerPermission(SUIVRE, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        Instant au = horloge.instant();
        return sources.depot().rechercher(contexte, new DepotMessagesDInterface.Recherche(
                        Optional.ofNullable(flux).filter(code -> !code.isBlank()), Optional.ofNullable(statut),
                        au.minus(Duration.ofDays(bornes(jours))), au, LIMITE))
                .stream().map(SuivreLesInterfaces::vue).toList();
    }

    public VueDetail message(ContexteAutorisation contexte, UUID identifiant) {
        contexte.exigerPermission(SUIVRE, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        return detail(message(contexte.etablissement(), contexte, identifiant));
    }

    @Journalise(ActeJournalise.LIRE_UN_MESSAGE_D_INTERFACE)
    public VueContenu contenu(ContexteAutorisation contexte, UUID identifiant) {
        contexte.exigerPermission(LIRE, Role.ROLE_TS_PILOTAGE);
        MessageDInterface message = message(contexte.etablissement(), contexte, identifiant);
        String brut = new String(sources.chiffrement().dechiffrer(contexte.etablissement(),
                sources.depot().contenu(contexte, message.identifiant())), StandardCharsets.UTF_8);
        return new VueContenu(identifiant.toString(),
                Arrays.stream(brut.split("\r\n|\r|\n")).filter(segment -> !segment.isBlank()).toList());
    }

    @Journalise(ActeJournalise.REPRENDRE_UN_MESSAGE_D_INTERFACE)
    public VueDetail reprendre(ContexteAutorisation contexte, UUID identifiant) {
        contexte.exigerPermission(REPRENDRE, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        MessageDInterface message = message(contexte.etablissement(), contexte, identifiant);
        if (!message.peutEtreRepris()) {
            throw new RegleMetierViolee("refus.application.interfacage.message-deja-traite-reprend",
                    "Ce message est déjà traité : il ne se reprend pas.");
        }
        // Un flux de fichiers entrants (I-CLSC, ADR-0112) se reprend comme un sortant : par son traitement propre.
        if (message.direction() == DirectionDeMessage.SORTANT || sources.sortants().containsKey(message.flux())) {
            RepriseSortante reprise = Optional.ofNullable(sources.sortants().get(message.flux())).orElseThrow(() ->
                    new RegleMetierViolee("refus.application.interfacage.flux-sortant-plus-offert-message-peut-etre",
                            "Le flux sortant « {{message}} » n'est plus offert : ce message ne peut être repris.",
                            ParametreDeRefus.texte("message", String.valueOf(message.flux()))));
            return detail(reprise.reprendre(message, contexte.identifiantUtilisateur()));
        }
        FluxHl7 flux = declares(contexte).stream().filter(declare -> declare.code().equals(message.flux())).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.interfacage.flux-plus-declare-message-peut-etre-repris",
                        "Le flux « {{message}} » n'est plus déclaré : ce message ne peut être repris.",
                        ParametreDeRefus.texte("message", String.valueOf(message.flux()))));
        return detail(moteur.reprendre(flux, message, contexte.identifiantUtilisateur()));
    }

    private List<FluxHl7> declares(ContexteAutorisation contexte) {
        return sources.flux().stream().filter(flux -> flux.etablissement().equals(contexte.etablissement())).toList();
    }

    private MessageDInterface message(IdentifiantEtablissement etablissement, ContexteAutorisation contexte,
                                      UUID identifiant) {
        return sources.depot().parIdentifiant(contexte, identifiant)
                .filter(message -> message.etablissement().equals(etablissement))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.interfacage.message-interface-introuvable",
                        "Message d'interface introuvable."));
    }

    private static int bornes(int jours) {
        return Math.clamp(jours, 1, JOURS_MAXIMUM);
    }

    private static BilanDeFlux vide(String flux) {
        return new BilanDeFlux(flux, DirectionDeMessage.ENTRANT, 0, 0, 0, 0, 0, 0, Optional.empty(), Optional.empty(),
                Optional.empty());
    }

    private static List<VueAlerte> alertes(String flux, BilanDeFlux bilan, Instant maintenant, long silenceAdmis) {
        List<VueAlerte> alertes = new ArrayList<>();
        if (bilan.enErreur() > 0) {
            alertes.add(new VueAlerte(flux, "ERREURS", bilan.enErreur() + " message(s) en erreur : corrigez la cause "
                    + "indiquée, puis reprenez-les."));
        }
        if (bilan.rejetes() > 0) {
            alertes.add(new VueAlerte(flux, "REJETS", bilan.rejetes() + " message(s) rejeté(s) : vérifiez avec "
                    + "l'émetteur la source, le type ou la version."));
        }
        boolean silencieux = silenceAdmis != Long.MAX_VALUE && bilan.dernierRecu().map(dernier ->
                Duration.between(dernier, maintenant).toHours() >= silenceAdmis).orElse(true);
        if (silencieux) {
            alertes.add(new VueAlerte(flux, "SILENCE", "Aucun message reçu depuis " + silenceAdmis + " h ou plus : "
                    + "vérifiez que l'émetteur est en marche et joint le bon port."));
        }
        return alertes;
    }

    private static VueFlux vue(String flux, List<String> sources, BilanDeFlux bilan) {
        return new VueFlux(flux, bilan.direction().name(), sources,
                bilan.recus(), bilan.traites(), bilan.enErreur(), bilan.rejetes(), bilan.doublons(), bilan.reprises(),
                bilan.delaiMoyenMs().orElse(null), bilan.delaiMaximalMs().orElse(null),
                bilan.dernierRecu().map(Instant::toString).orElse(null));
    }

    private static VueMessage vue(MessageDInterface message) {
        MessageDInterface.Traitement dernier = message.dernier();
        return new VueMessage(message.identifiant().toString(), message.flux(), message.direction().name(),
                message.provenance().source(), message.provenance().type(), message.provenance().identifiantDeMessage(),
                message.provenance().version(), message.recuLe().toString(),
                message.provenance().dateDuMessage().map(Instant::toString).orElse(null), message.statut().name(),
                message.statut().enClair(), dernier.accuse().name(), dernier.code().map(code -> code.code()).orElse(null),
                dernier.description(), message.doublons(), message.reprises(),
                message.delai().map(Duration::toMillis).orElse(null), message.peutEtreRepris());
    }

    private static VueDetail detail(MessageDInterface message) {
        return new VueDetail(vue(message), message.traitements().stream().map(traitement -> new VueTraitement(
                traitement.statut().name(), traitement.statut().enClair(), traitement.accuse().name(),
                traitement.code().map(code -> code.code()).orElse(null),
                traitement.code().map(code -> code.libelle()).orElse(null), traitement.segment(),
                traitement.description(), traitement.par(), traitement.le().toString())).toList());
    }
}
