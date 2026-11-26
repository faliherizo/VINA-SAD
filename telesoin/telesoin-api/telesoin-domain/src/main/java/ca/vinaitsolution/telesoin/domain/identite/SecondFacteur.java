package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Second facteur d'authentification d'un compte.
 *
 * <p>Agrégat distinct de {@link CompteUtilisateur}, et non un champ de plus : le second facteur a
 * son propre cycle de vie — on l'amorce, on le confirme, on le retire — et surtout il est
 * <strong>facultatif par compte</strong>. C'est ce qui permet de l'imposer par vagues plutôt que
 * du jour au lendemain à quatre cents personnes, dont certaines n'ont pas de téléphone à portée.
 *
 * <p>Cinq règles y sont écrites, et chacune répond à une manière connue de perdre un compte ou de
 * contourner la protection :
 *
 * <ol>
 *   <li><strong>On ne l'active jamais sans preuve.</strong> Amorcer donne un secret ; il ne
 *       protège rien tant que la personne n'a pas produit un code qui en découle. Activer sans
 *       cette preuve, c'est enfermer quelqu'un hors de son propre compte — la faute la plus
 *       coûteuse, parce qu'elle ne se découvre qu'à la connexion suivante ;</li>
 *   <li><strong>Un code ne sert qu'une fois.</strong> Un code lu par-dessus l'épaule, resté dans
 *       un journal de relais ou rejoué par un intermédiaire ne vaut plus rien ;</li>
 *   <li><strong>La tolérance d'horloge est d'un pas, pas davantage.</strong> Élargir la fenêtre
 *       multiplie d'autant les codes acceptés à un instant donné ;</li>
 *   <li><strong>Le verrouillage suit la même règle que le mot de passe.</strong> Sans lui, six
 *       chiffres se devinent par force en quelques heures ;</li>
 *   <li><strong>Les codes de secours sont empreints et à usage unique.</strong> Conservés en clair,
 *       ils vaudraient le second facteur lui-même pour qui lit la base.</li>
 * </ol>
 */
public final class SecondFacteur {

    /** Même politique que le mot de passe : une seule règle à comprendre pour l'exploitation. */
    public static final int ECHECS_AVANT_VERROUILLAGE = CompteUtilisateur.ECHECS_AVANT_VERROUILLAGE;
    public static final Duration DUREE_DE_VERROUILLAGE = CompteUtilisateur.DUREE_DE_VERROUILLAGE;

    /** Un pas de part et d'autre : une dérive d'horloge, non une fenêtre de commodité. */
    public static final int TOLERANCE_EN_PAS = 1;

    public static final int CODES_DE_SECOURS = 8;

    public enum Etat {
        /** Secret remis, preuve non faite : ce facteur ne protège rien et n'empêche rien. */
        EN_ATTENTE_DE_PREUVE,
        ACTIF,
    }

    private final String identifiantCompte;
    private final String secret;
    private Etat etat;
    private final Set<String> empreintesDeSecours = new LinkedHashSet<>();
    private Long dernierPasAccepte;
    private int echecsConsecutifs;
    private Instant verrouilleJusqua;

    private SecondFacteur(String identifiantCompte, String secret, Etat etat) {
        this.identifiantCompte = identifiantCompte;
        this.secret = secret;
        this.etat = etat;
    }

    /** Amorce : le secret est remis, mais rien n'est encore exigé à la connexion. */
    public static SecondFacteur amorcer(String identifiantCompte, String secret) {
        if (identifiantCompte == null || identifiantCompte.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.identite.second-facteur-rattache-compte",
                    "Un second facteur se rattache à un compte.");
        }
        if (secret == null || secret.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.identite.second-facteur-sans-secret-verifie-rien",
                    "Un second facteur sans secret ne vérifie rien.");
        }
        return new SecondFacteur(identifiantCompte, secret, Etat.EN_ATTENTE_DE_PREUVE);
    }

    /** État tel que la base le porte. */
    public record EtatPersiste(Etat etat, Set<String> empreintesDeSecours, Long dernierPasAccepte,
                               int echecsConsecutifs, Instant verrouilleJusqua) {
    }

    public static SecondFacteur reconstituer(String identifiantCompte, String secret,
                                             EtatPersiste persiste) {
        SecondFacteur facteur = new SecondFacteur(identifiantCompte, secret, persiste.etat());
        facteur.empreintesDeSecours.addAll(
                persiste.empreintesDeSecours() == null ? Set.of() : persiste.empreintesDeSecours());
        facteur.dernierPasAccepte = persiste.dernierPasAccepte();
        facteur.echecsConsecutifs = persiste.echecsConsecutifs();
        facteur.verrouilleJusqua = persiste.verrouilleJusqua();
        return facteur;
    }

    public String identifiantCompte() {
        return identifiantCompte;
    }

    public String secret() {
        return secret;
    }

    public Etat etat() {
        return etat;
    }

    public boolean estActif() {
        return etat == Etat.ACTIF;
    }

    public EtatPersiste etatPersiste() {
        return new EtatPersiste(etat, Set.copyOf(empreintesDeSecours), dernierPasAccepte,
                echecsConsecutifs, verrouilleJusqua);
    }

    public boolean estVerrouilleA(Instant maintenant) {
        return verrouilleJusqua != null && maintenant.isBefore(verrouilleJusqua);
    }

    public int codesDeSecoursRestants() {
        return empreintesDeSecours.size();
    }

    /**
     * Confirme l'amorce : la personne prouve qu'elle sait produire un code.
     *
     * <p>Sans cette étape, on activerait un second facteur sur la foi d'un secret que la personne
     * n'a peut-être jamais réussi à enregistrer — code mal recopié, application refermée trop tôt,
     * téléphone changé entre-temps. Elle ne s'en apercevrait qu'à la connexion suivante, hors de
     * son compte, et il faudrait une intervention administrative pour l'en sortir.
     */
    public List<String> confirmer(String code, CalculTotp calcul, GenerateurDeSecret generateur,
                                  EmpreinteMotDePasse empreinte, Instant maintenant) {
        if (etat == Etat.ACTIF) {
            throw new RegleMetierViolee("refus.domaine.identite.second-facteur-deja-actif",
                    "Ce second facteur est déjà actif.");
        }
        Long pas = pasConcordant(code, calcul, maintenant);
        if (pas == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.identite.code-correspond-verifiez-heure-votre-appareil", "Ce code ne correspond pas. Vérifiez l'heure de votre appareil, puis reprenez "
                            + "le code affiché.");
        }
        etat = Etat.ACTIF;
        dernierPasAccepte = pas;
        return engendrerLesCodesDeSecours(generateur, empreinte);
    }

    /**
     * Vérifie un code à la connexion.
     *
     * @return vrai si le code est accepté ; l'échec incrémente le compteur et peut verrouiller
     */
    public boolean verifier(String code, CalculTotp calcul, Instant maintenant) {
        if (etat != Etat.ACTIF) {
            throw new RegleMetierViolee("refus.domaine.identite.second-facteur-actif",
                    "Ce second facteur n'est pas actif.");
        }
        if (estVerrouilleA(maintenant)) {
            throw new RegleMetierViolee(
                    "refus.domaine.identite.trop-codes-errones-reprenez-quelques-minutes", "Trop de codes erronés. Reprenez dans quelques minutes.");
        }
        Long pas = pasConcordant(code, calcul, maintenant);
        if (pas == null) {
            constaterUnEchec(maintenant);
            return false;
        }
        dernierPasAccepte = pas;
        echecsConsecutifs = 0;
        verrouilleJusqua = null;
        return true;
    }

    /**
     * Consomme un code de secours.
     *
     * <p>Usage unique, et empreinte comparée plutôt que valeur : ces codes existent pour le jour où
     * le téléphone est perdu, cassé ou resté à la maison. Les garder en clair reviendrait à ranger
     * la clef de secours sous le paillasson.
     */
    public boolean consommerUnCodeDeSecours(String code, EmpreinteMotDePasse empreinte,
                                            Instant maintenant) {
        if (etat != Etat.ACTIF) {
            throw new RegleMetierViolee("refus.domaine.identite.second-facteur-actif",
                    "Ce second facteur n'est pas actif.");
        }
        if (estVerrouilleA(maintenant)) {
            throw new RegleMetierViolee("refus.domaine.identite.trop-codes-errones-reprenez-quelques-minutes",
                    "Trop de codes erronés. Reprenez dans quelques minutes.");
        }
        String trouvee = empreintesDeSecours.stream()
                .filter(candidate -> empreinte.correspond(normaliser(code), candidate))
                .findFirst()
                .orElse(null);
        if (trouvee == null) {
            constaterUnEchec(maintenant);
            return false;
        }
        empreintesDeSecours.remove(trouvee);
        echecsConsecutifs = 0;
        verrouilleJusqua = null;
        return true;
    }

    /** Réengendre les codes de secours : les précédents cessent aussitôt de valoir. */
    public List<String> renouvelerLesCodesDeSecours(GenerateurDeSecret generateur,
                                                    EmpreinteMotDePasse empreinte) {
        if (etat != Etat.ACTIF) {
            throw new RegleMetierViolee("refus.domaine.identite.second-facteur-actif",
                    "Ce second facteur n'est pas actif.");
        }
        return engendrerLesCodesDeSecours(generateur, empreinte);
    }

    private List<String> engendrerLesCodesDeSecours(GenerateurDeSecret generateur,
                                                    EmpreinteMotDePasse empreinte) {
        empreintesDeSecours.clear();
        List<String> enClair = new ArrayList<>();
        for (int rang = 0; rang < CODES_DE_SECOURS; rang++) {
            String code = normaliser(generateur.codeDeSecours());
            enClair.add(code);
            empreintesDeSecours.add(empreinte.calculer(code));
        }
        // Rendus une seule fois : ce que l'appelant n'affiche pas maintenant est perdu.
        return List.copyOf(enClair);
    }

    /**
     * Le pas de la fenêtre auquel ce code correspond, s'il en existe un.
     *
     * <p>Rend le pas plutôt qu'un simple oui-ou-non, et c'est ce qui évite une seconde boucle
     * identique pour retrouver ce que la première venait de découvrir. Cette duplication laissait
     * un chemin de sortie que rien ne pouvait atteindre — on n'y entrait qu'après une concordance —
     * et donc une ligne impossible à couvrir. Un code inatteignable n'est pas un détail de
     * couverture : c'est un morceau de programme dont personne ne peut dire ce qu'il ferait.
     *
     * <p>Le rejet d'un pas déjà accepté vient avant la comparaison : sans lui, un code intercepté
     * resterait valable pendant toute sa tranche, c'est-à-dire exactement le temps dont dispose
     * qui l'a lu.
     */
    private Long pasConcordant(String code, CalculTotp calcul, Instant maintenant) {
        String propre = normaliser(code);
        if (propre.isEmpty()) {
            return null;
        }
        long pasCourant = pasDe(maintenant);
        for (long decalage = -TOLERANCE_EN_PAS; decalage <= TOLERANCE_EN_PAS; decalage++) {
            long pas = pasCourant + decalage;
            if (dernierPasAccepte != null && pas <= dernierPasAccepte) {
                continue;
            }
            if (propre.equals(calcul.codePour(secret, pas))) {
                return pas;
            }
        }
        return null;
    }

    private void constaterUnEchec(Instant maintenant) {
        echecsConsecutifs++;
        if (echecsConsecutifs >= ECHECS_AVANT_VERROUILLAGE) {
            verrouilleJusqua = maintenant.plus(DUREE_DE_VERROUILLAGE);
            echecsConsecutifs = 0;
        }
    }

    private static long pasDe(Instant maintenant) {
        return maintenant.getEpochSecond() / CalculTotp.SECONDES_PAR_PAS;
    }

    /** Les codes se recopient à la main : espaces et tirets n'y changent rien. */
    private static String normaliser(String code) {
        return code == null ? "" : code.replaceAll("[\\s-]", "").toUpperCase();
    }
}
