package ca.vinaitsolution.telesoin.application.facturation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.facturation.DepotGrillesTarifaires;
import ca.vinaitsolution.telesoin.domain.facturation.GrilleTarifaire;
import ca.vinaitsolution.telesoin.domain.facturation.LectureDeGrille;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Importer la grille tarifaire d'un prestataire (critère 9.1, US-469) : un fichier CSV essayé à blanc — chaque ligne
 * acceptée ou refusée avec son numéro et sa raison, rien n'est écrit —, puis mis en vigueur avec un motif, s'il n'a
 * aucune ligne refusée. Chaque mise en vigueur est une version datée; ses tarifs l'emportent sur les plus anciens.
 */
public class ImporterLesGrillesTarifaires {

    private final Registres registres;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    /** Les grilles, le répertoire des partenaires (leurs ententes) et les services de l'établissement par code. */
    public record Registres(DepotGrillesTarifaires grilles, DepotPartenaires partenaires,
                            Function<IdentifiantEtablissement, Map<String, IdentifiantValeur>> services) {
    }

    /** Un fichier de grille, tel quel; le motif ne sert qu'à la mise en vigueur. */
    public record Fichier(String contenu, String motif) {
    }

    public record VueRefus(int ligne, String motif) {
    }

    public record VueEssai(int acceptees, List<VueRefus> refus, boolean applicable) {
    }

    public record VueGrille(String identifiant, int numero, int tarifs, String empreinte, String motif, String par,
                            String le) {
    }

    public ImporterLesGrillesTarifaires(Registres registres, Clock horloge, Supplier<UUID> identifiants) {
        this.registres = registres;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** L'essai à blanc : ce que la grille donnerait, sans rien écrire. */
    public VueEssai essayer(ContexteAutorisation contexte, UUID partenaire, Fichier fichier) {
        return vue(lire(contexte, partenaire, fichier));
    }

    @Journalise(ActeJournalise.METTRE_EN_VIGUEUR_UNE_GRILLE_TARIFAIRE)
    public VueGrille mettreEnVigueur(ContexteAutorisation contexte, UUID partenaire, Fichier fichier) {
        LectureDeGrille.Lecture lecture = lire(contexte, partenaire, fichier);
        if (!lecture.estApplicable()) {
            throw new RegleMetierViolee("refus.application.facturation.grille-lignes-refusees-corrigez-essayez-nouveau",
                    "La grille a des lignes refusées : corrigez-les, essayez-la de nouveau, puis "
                    + "mettez-la en vigueur.");
        }
        Instant maintenant = horloge.instant();
        String par = contexte.identifiantUtilisateur();
        List<GrilleTarifaire> anciennes = registres.grilles().duPartenaire(contexte, partenaire);
        GrilleTarifaire grille = new GrilleTarifaire(identifiants.get(), contexte.etablissement(), partenaire,
                anciennes.size() + 1, empreinte(fichier.contenu()), lecture.lignes().size(), fichier.motif(), par,
                maintenant);
        List<Tarif> tarifs = lecture.lignes().stream().map(ligne -> new Tarif(identifiants.get(),
                contexte.etablissement(), ligne.entente(), ligne.service(), ligne.unite(), ligne.prixEnCents(),
                ligne.du(), ligne.au(), par, maintenant)).toList();
        registres.grilles().mettreEnVigueur(grille, tarifs);
        return vue(grille);
    }

    public List<VueGrille> versions(ContexteAutorisation contexte, UUID partenaire) {
        exiger(contexte, partenaire);
        return registres.grilles().duPartenaire(contexte, partenaire).stream()
                .map(ImporterLesGrillesTarifaires::vue).toList();
    }

    private LectureDeGrille.Lecture lire(ContexteAutorisation contexte, UUID partenaire, Fichier fichier) {
        exiger(contexte, partenaire);
        Map<String, LectureDeGrille.EntenteConnue> ententes = registres.partenaires().ententes(contexte, partenaire)
                .stream().collect(Collectors.toMap(entente -> entente.reference(), entente ->
                        new LectureDeGrille.EntenteConnue(entente.identifiant(), entente.services()),
                        (premiere, seconde) -> premiere));
        return LectureDeGrille.lire(fichier.contenu(), ententes,
                registres.services().apply(contexte.etablissement()));
    }

    private void exiger(ContexteAutorisation contexte, UUID partenaire) {
        contexte.exigerPermission(RapprocherLesFactures.RAPPROCHER, Role.ROLE_TS_PILOTAGE);
        registres.partenaires().partenaire(contexte, partenaire)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.facturation.partenaire-introuvable",
                        "Partenaire introuvable."));
    }

    private static VueEssai vue(LectureDeGrille.Lecture lecture) {
        return new VueEssai(lecture.lignes().size(), lecture.refus().stream()
                .map(refus -> new VueRefus(refus.ligne(), refus.motif())).toList(), lecture.estApplicable());
    }

    private static VueGrille vue(GrilleTarifaire grille) {
        return new VueGrille(grille.identifiant().toString(), grille.numero(), grille.tarifs(), grille.empreinte(),
                grille.motif(), grille.par(), grille.le().toString());
    }

    static String empreinte(String contenu) {
        return condenser("SHA-256", contenu);
    }

    /**
     * L'algorithme est un paramètre, comme dans {@code ArchivageDesDossiers} et {@code EmpreinteDuContenu} : le
     * rattrapage imposé par {@code MessageDigest.getInstance} devient atteignable par un essai.
     */
    static String condenser(String algorithme, String contenu) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme)
                    .digest(contenu.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException absente) {
            throw new IllegalStateException("L'algorithme « %s » devrait être disponible.".formatted(algorithme),
                    absente);
        }
    }
}
