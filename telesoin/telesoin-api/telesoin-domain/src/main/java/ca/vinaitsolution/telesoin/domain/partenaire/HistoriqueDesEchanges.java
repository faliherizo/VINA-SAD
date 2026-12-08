package ca.vinaitsolution.telesoin.domain.partenaire;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * L'historique chronologique des échanges avec les partenaires sur une demande de service (critères 8.2 et 8.4,
 * addenda 2, Q21, US-599) : une seule chronologie — qui, quand, quoi, dans les deux sens — composée des faits que
 * chaque module garde déjà en ajout seul. Rien n'y est recopié; rien ne s'y écrit.
 *
 * <p>Deux lectures : celle de l'établissement, tous partenaires confondus, et celle du portail, bornée au partenaire de
 * la personne, aux fonctions que son type ouvre, et sans contenu hors consentement ou hors de la durée du mandat.
 * Immuable : chaque ajout rend un nouvel historique.
 */
public final class HistoriqueDesEchanges {

    /** Les faits d'un mandat, lus chacun en une requête par le cas d'utilisation. */
    public record FaitsDuMandat(Mandat mandat, List<MessageDeMandat> messages, List<Signalement> signalements,
                                List<PartageDePiece> partages, List<PieceDeposeeParLePartenaire> depots) {

        public FaitsDuMandat {
            Objects.requireNonNull(mandat, "mandat");
            messages = List.copyOf(messages);
            signalements = List.copyOf(signalements);
            partages = List.copyOf(partages);
            depots = List.copyOf(depots);
        }
    }

    private final List<EchangeAvecUnPartenaire> echanges;
    private final Map<UUID, Instant> mandatsConfiesLe;

    private HistoriqueDesEchanges(List<EchangeAvecUnPartenaire> echanges, Map<UUID, Instant> mandatsConfiesLe) {
        this.echanges = List.copyOf(echanges);
        this.mandatsConfiesLe = Map.copyOf(mandatsConfiesLe);
    }

    public static HistoriqueDesEchanges vide() {
        return new HistoriqueDesEchanges(List.of(), Map.of());
    }

    /** Ajoute un échange lu ailleurs — une orientation, sa réponse, un commentaire. */
    public HistoriqueDesEchanges avec(EchangeAvecUnPartenaire echange) {
        Objects.requireNonNull(echange, "echange");
        List<EchangeAvecUnPartenaire> tous = new ArrayList<>(echanges);
        tous.add(echange);
        return new HistoriqueDesEchanges(tous, mandatsConfiesLe);
    }

    /**
     * Ajoute ce qui s'est échangé sur un mandat : messages, signalements et leur prise en charge, pièces partagées et
     * leur retrait, pièces déposées et la décision de l'équipe, fin du mandat.
     *
     * @param titres le titre d'une pièce du dossier partagée, s'il se lit encore
     */
    public HistoriqueDesEchanges avecLeMandat(FaitsDuMandat faits, Function<UUID, Optional<String>> titres) {
        Objects.requireNonNull(titres, "titres");
        Mandat mandat = faits.mandat();
        EchangesDuMandat du = new EchangesDuMandat(mandat);
        List<EchangeAvecUnPartenaire> tous = new ArrayList<>(echanges);
        faits.messages().forEach(m -> tous.add(du.echange(m.ecritLe(), NatureDEchange.MESSAGE, m.auteur(), m.cote(),
                m.texte())));
        faits.signalements().forEach(s -> tous.addAll(du.signalement(s)));
        faits.partages().forEach(p -> tous.addAll(du.partage(p, titres.apply(p.piece()).orElse(null))));
        faits.depots().forEach(d -> tous.addAll(du.depot(d)));
        mandat.fin().ifPresent(fin -> tous.add(du.echange(fin.le(), NatureDEchange.MANDAT_TERMINE, fin.par(),
                CoteDeLEchange.ETABLISSEMENT, fin.motif())));
        Map<UUID, Instant> confies = new HashMap<>(mandatsConfiesLe);
        confies.put(mandat.identifiant(), mandat.confieLe());
        return new HistoriqueDesEchanges(tous, confies);
    }

    /** La chronologie de l'établissement : tous les échanges, du plus ancien au plus récent. */
    public List<EchangeAvecUnPartenaire> chronologie() {
        return echanges.stream().sorted(Comparator.comparing(EchangeAvecUnPartenaire::le)).toList();
    }

    /** La même chronologie, sans aucun contenu : l'usager n'admet plus le partage avec les partenaires. */
    public List<EchangeAvecUnPartenaire> chronologieSansContenu() {
        return chronologie().stream().map(EchangeAvecUnPartenaire::sansContenu).toList();
    }

    /**
     * La chronologie qu'en lit le partenaire à son portail : ses seuls échanges, ceux des fonctions que son type ouvre;
     * le contenu caché si l'usager n'admet plus le partage, ou sur un mandat sorti de la durée permise.
     */
    public List<EchangeAvecUnPartenaire> auPortail(UUID partenaire, ReglesDuTypeDePartenaire regles, boolean consenti,
                                                   Instant maintenant) {
        Objects.requireNonNull(partenaire, "partenaire");
        return chronologie().stream()
                .filter(echange -> echange.partenaire().equals(partenaire))
                .filter(echange -> echange.nature().fonction().map(regles::ouvre).orElse(true))
                .map(echange -> consenti && dansLaDuree(echange, regles, maintenant) ? echange : echange.sansContenu())
                .toList();
    }

    private boolean dansLaDuree(EchangeAvecUnPartenaire echange, ReglesDuTypeDePartenaire regles, Instant maintenant) {
        return echange.mandat().map(mandatsConfiesLe::get)
                .map(confieLe -> regles.mandatDansLaDuree(confieLe, maintenant)).orElse(true);
    }

    /** Les échanges d'un mandat : même partenaire, même équipe, même mandat. */
    private record EchangesDuMandat(Mandat mandat) {

        EchangeAvecUnPartenaire echange(Instant le, NatureDEchange nature, String auteur, CoteDeLEchange cote,
                                        String contenu) {
            return new EchangeAvecUnPartenaire(le, nature, auteur, cote, mandat.partenaire(), mandat.equipe(),
                    Optional.of(mandat.identifiant()), Optional.ofNullable(contenu));
        }

        List<EchangeAvecUnPartenaire> signalement(Signalement signalement) {
            List<EchangeAvecUnPartenaire> lignes = new ArrayList<>();
            lignes.add(echange(signalement.signaleLe(), NatureDEchange.SIGNALEMENT, signalement.signalePar(),
                    CoteDeLEchange.PARTENAIRE, signalement.description()));
            signalement.priseEnCharge().ifPresent(prise -> lignes.add(echange(prise.le(),
                    NatureDEchange.SIGNALEMENT_PRIS_EN_CHARGE, prise.par(), CoteDeLEchange.ETABLISSEMENT,
                    prise.suite())));
            return lignes;
        }

        List<EchangeAvecUnPartenaire> partage(PartageDePiece partage, String titre) {
            List<EchangeAvecUnPartenaire> lignes = new ArrayList<>();
            lignes.add(echange(partage.le(), NatureDEchange.PIECE_PARTAGEE, partage.par(), CoteDeLEchange.ETABLISSEMENT,
                    titre));
            partage.retrait().ifPresent(retrait -> lignes.add(echange(retrait.le(), NatureDEchange.PARTAGE_RETIRE,
                    retrait.par(), CoteDeLEchange.ETABLISSEMENT, retrait.motif())));
            return lignes;
        }

        List<EchangeAvecUnPartenaire> depot(PieceDeposeeParLePartenaire depot) {
            List<EchangeAvecUnPartenaire> lignes = new ArrayList<>();
            lignes.add(echange(depot.depot().le(), NatureDEchange.PIECE_DEPOSEE, depot.depot().par(),
                    CoteDeLEchange.PARTENAIRE, depot.fichier().titre()));
            depot.decision().ifPresent(decision -> lignes.add(echange(decision.le(), decision.acceptee()
                            ? NatureDEchange.PIECE_ACCEPTEE : NatureDEchange.PIECE_REFUSEE, decision.par(),
                    CoteDeLEchange.ETABLISSEMENT, decision.motif())));
            return lignes;
        }
    }
}
