package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Fournisseur d'identités d'un établissement, au sens d'OpenID Connect (devis 18.1, 18.2, 18.12;
 * ADR-0025).
 *
 * <p>Un par établissement : chaque organisme public contrôle l'authentification de ses propres
 * utilisateurs, et un fournisseur ne peut attester que des comptes de l'établissement qui l'a
 * déclaré.
 *
 * <p><strong>Minimisation (18.2).</strong> Seule la portée {@code openid} est demandée par défaut :
 * elle suffit à obtenir l'identifiant. Toute portée de plus (nom, courriel, groupes) fait entrer des
 * attributs que la plateforme n'utilise pas pour autoriser; elle n'est admise qu'accompagnée de la
 * référence de l'approbation de l'organisme.
 *
 * @param revendicationDIdentifiant nom de la revendication du jeton qui porte l'identifiant
 *                                  institutionnel, rapproché de l'identifiant de connexion du compte à la
 *                                  première connexion seulement; ensuite, le sujet ({@code iss} + {@code sub})
 *                                  fait foi ({@link LiaisonInstitutionnelle}, ADR-0158)
 * @param portees                   portées demandées en plus d'{@code openid}
 * @param approbationDesAttributs   référence de la décision de l'organisme qui approuve ces portées
 * @param mfaExigeeDuFournisseur    refuse tout jeton qui n'atteste pas une authentification
 *                                  multifacteur ({@code amr} contient {@code mfa})
 * @param secret                    référence de ce qui authentifie la plateforme : le secret partagé, ou — pour
 *                                  {@link MethodeDAuthentificationDuClient#CERTIFICAT} — la clef privée et le
 *                                  certificat au format PEM, tels qu'Azure Key Vault les rend (ADR-0249)
 * @param methodeDuClient           authentification du client à l'échange du code; secret partagé par défaut
 * @param locataire                 locataire Entra ID attendu dans {@code tid}, ou {@code null} hors Entra ID
 * @param lireLesGroupes            lit la revendication {@code groups}, qui ne sert qu'à <em>proposer</em> des rôles à
 *                                  la première connexion; un attribut de plus, donc soumis à l'approbation de
 *                                  l'organisme comme une portée (18.2)
 */
public record ConfigurationDeFederation(IdentifiantEtablissement etablissement, String libelle, URI emetteur,
                                        String identifiantClient, ReferenceDeSecret secret,
                                        String revendicationDIdentifiant, List<String> portees,
                                        String approbationDesAttributs, boolean mfaExigeeDuFournisseur,
                                        boolean active, String modifieePar, Instant modifieeA,
                                        MethodeDAuthentificationDuClient methodeDuClient, LocataireEntra locataire,
                                        boolean lireLesGroupes) {

    public static final String PORTEE_MINIMALE = "openid";

    private static final Pattern PORTEE = Pattern.compile("[A-Za-z0-9_.:/-]{1,64}");
    private static final Pattern REVENDICATION = Pattern.compile("[A-Za-z_][A-Za-z0-9_:.-]{0,63}");
    private static final int LONGUEUR_LIBELLE = 80;
    private static final Set<String> AUTORITES_MULTI_LOCATAIRES = Set.of("common", "organizations", "consumers");

    public ConfigurationDeFederation {
        if (etablissement == null || secret == null || estVide(modifieePar) || modifieeA == null) {
            throw new RegleMetierViolee("refus.domaine.identite.fournisseur-identites-appartient-etablissement",
                    "Un fournisseur d'identités appartient à un établissement, désigne son "
                    + "secret et porte son auteur.");
        }
        libelle = exigerLibelle(libelle);
        exigerEmetteur(emetteur);
        if (estVide(identifiantClient) || identifiantClient.strip().length() > 255) {
            throw new RegleMetierViolee("refus.domaine.identite.identifiant-client-attribue-fournisseur",
                    "L'identifiant de client attribué par le fournisseur est obligatoire.");
        }
        identifiantClient = identifiantClient.strip();
        if (revendicationDIdentifiant == null || !REVENDICATION.matcher(revendicationDIdentifiant.strip()).matches()) {
            throw new RegleMetierViolee("refus.domaine.identite.revendication-portant-identifiant-institutionnel",
                    "La revendication portant l'identifiant institutionnel est un nom simple "
                    + "(par exemple « preferred_username » ou « oid »).");
        }
        revendicationDIdentifiant = revendicationDIdentifiant.strip();
        portees = supplementaires(portees);
        approbationDesAttributs = estVide(approbationDesAttributs) ? null : approbationDesAttributs.strip();
        if (!portees.isEmpty() && approbationDesAttributs == null) {
            throw new RegleMetierViolee("refus.domaine.identite.portee-dela-openid-fait-transmettre-attributs",
                    "Une portée au-delà d'« openid » fait transmettre des attributs que "
                    + "l'autorisation n'utilise pas : elle exige la référence de l'approbation de l'organisme.");
        }
        if (lireLesGroupes && approbationDesAttributs == null) {
            throw new RegleMetierViolee("refus.domaine.identite.groupes-exigent-approbation",
                    "Lire les groupes du jeton fait transmettre un attribut de plus : cela exige la référence de "
                    + "l'approbation de l'organisme.");
        }
        methodeDuClient = methodeDuClient == null ? MethodeDAuthentificationDuClient.SECRET_PARTAGE : methodeDuClient;
        exigerLocataireConcordant(emetteur, locataire);
    }

    /** Sans authentification par certificat, sans locataire déclaré ni lecture des groupes (avant ADR-0249). */
    public ConfigurationDeFederation(IdentifiantEtablissement etablissement, String libelle, URI emetteur,
                                     String identifiantClient, ReferenceDeSecret secret,
                                     String revendicationDIdentifiant, List<String> portees,
                                     String approbationDesAttributs, boolean mfaExigeeDuFournisseur, boolean active,
                                     String modifieePar, Instant modifieeA) {
        this(etablissement, libelle, emetteur, identifiantClient, secret, revendicationDIdentifiant, portees,
                approbationDesAttributs, mfaExigeeDuFournisseur, active, modifieePar, modifieeA,
                MethodeDAuthentificationDuClient.SECRET_PARTAGE, null, false);
    }

    /** La plateforme s'authentifie-t-elle par certificat ({@code private_key_jwt}) ? */
    public boolean parCertificat() {
        return methodeDuClient == MethodeDAuthentificationDuClient.CERTIFICAT;
    }

    /** Les portées envoyées au fournisseur, {@code openid} en tête. */
    public String porteesDemandees() {
        StringBuilder demandees = new StringBuilder(PORTEE_MINIMALE);
        portees.forEach(portee -> demandees.append(' ').append(portee));
        return demandees.toString();
    }

    private static String exigerLibelle(String libelle) {
        if (estVide(libelle) || libelle.strip().length() > LONGUEUR_LIBELLE) {
            throw new RegleMetierViolee("refus.domaine.identite.libelle-affiche-bouton-connexion-compte-1-80",
                    "Le libellé, affiché sur le bouton de connexion, compte de 1 à 80 caractères.");
        }
        return libelle.strip();
    }

    /**
     * HTTPS seulement, sauf sur la machine elle-même.
     *
     * <p>Le jeton est validé par signature, mais la découverte et les clefs publiques arrivent par ce
     * canal : en clair, qui s'intercale fournit ses propres clefs. L'exception locale sert aux essais
     * et au développement, où le fournisseur simulé tourne sur le même hôte.
     */
    private static void exigerEmetteur(URI emetteur) {
        if (emetteur == null || !emetteur.isAbsolute() || emetteur.getHost() == null
                || emetteur.getQuery() != null || emetteur.getFragment() != null) {
            throw new RegleMetierViolee("refus.domaine.identite.emetteur-adresse-absolue-publiee-fournisseur",
                    "L'émetteur est l'adresse absolue publiée par le fournisseur.");
        }
        String schema = emetteur.getScheme().toLowerCase(Locale.ROOT);
        boolean local = "localhost".equals(emetteur.getHost()) || "127.0.0.1".equals(emetteur.getHost());
        if (!"https".equals(schema) && !("http".equals(schema) && local)) {
            throw new RegleMetierViolee("refus.domaine.identite.emetteur-joint-https-decouverte-clefs-signature",
                    "L'émetteur se joint en HTTPS : la découverte et les clefs de signature "
                    + "transitent par ce canal.");
        }
        if (AUTORITES_MULTI_LOCATAIRES.contains(premierSegment(emetteur.getPath()))) {
            /*
             * « common », « organizations » et « consumers » (Entra ID) n'émettent pas : ce sont des autorités qui
             * acceptent les comptes de n'importe quel locataire. Un établissement déclarerait ainsi tous les annuaires
             * du monde; l'émetteur est celui de SON locataire (https://login.microsoftonline.com/<tid>/v2.0).
             */
            throw new RegleMetierViolee("refus.domaine.identite.emetteur-multi-locataire-refuse",
                    "L'émetteur est celui du locataire de l'établissement, et non une autorité multi-locataire "
                    + "(common, organizations, consumers).");
        }
    }

    /**
     * Un émetteur dont le premier segment est un locataire (Entra ID : {@code /<tid>/v2.0}) doit nommer le locataire
     * déclaré : sinon la vérification du {@code tid} refuserait chaque jeton, ou — pire — l'exploitant croirait
     * vérifier un locataire qu'il ne vérifie pas.
     */
    private static void exigerLocataireConcordant(URI emetteur, LocataireEntra locataire) {
        if (locataire == null) {
            return;
        }
        String segment = premierSegment(emetteur.getPath());
        boolean segmentEstUnLocataire = segment.matches("[0-9a-f]{8}-[0-9a-f-]{27}");
        if (segmentEstUnLocataire && !locataire.concordeAvec(segment)) {
            throw new RegleMetierViolee("refus.domaine.identite.locataire-discordant-emetteur",
                    "Le locataire déclaré n'est pas celui de l'émetteur : ils doivent nommer le même Tenant ID.");
        }
    }

    /** Jamais nul : l'émetteur a un hôte (exigerEmetteur), donc une adresse hiérarchique, au chemin vide au plus. */
    private static String premierSegment(String chemin) {
        String sansBarre = chemin.replaceFirst("^/+", "");
        int fin = sansBarre.indexOf('/');
        return (fin < 0 ? sansBarre : sansBarre.substring(0, fin)).toLowerCase(Locale.ROOT);
    }

    private static List<String> supplementaires(List<String> portees) {
        Set<String> retenues = new LinkedHashSet<>();
        for (String portee : portees == null ? List.<String>of() : portees) {
            String nette = portee == null ? "" : portee.strip();
            if (!PORTEE.matcher(nette).matches()) {
                throw new RegleMetierViolee("refus.domaine.identite.portee-invalide",
                        "Portée invalide : « {{portee}} ».",
                        ParametreDeRefus.texte("portee", String.valueOf(portee)));
            }
            if (!PORTEE_MINIMALE.equals(nette)) {
                retenues.add(nette);
            }
        }
        return List.copyOf(retenues);
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}
