package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

/**
 * Limitation de débit des points d'authentification (devis 18.14).
 *
 * <p>Deux limites, contre deux attaques. Par <strong>identifiant</strong> : la force brute et le
 * dictionnaire visent un compte; le verrouillage les arrête aussi, mais il se déclenche sur des
 * comptes existants seulement et n'empêche pas le sondage. Par <strong>adresse</strong> : la
 * pulvérisation et le bourrage d'identifiants essaient un mot de passe sur beaucoup de comptes, et
 * aucun compte n'atteint jamais son seuil de verrouillage.
 *
 * <p>Les limites sont celles de la plateforme, non de l'établissement : avant l'authentification,
 * on ne sait pas encore de quel établissement relève la tentative.
 */
public class FreinDesTentatives {

    /** Au plus {@code tentatives} dans toute fenêtre glissante de cette durée. */
    public record Limite(int tentatives, Duration fenetre) {

        public Limite {
            if (tentatives < 1 || fenetre == null || fenetre.isNegative() || fenetre.isZero()) {
                throw new RegleMetierViolee("refus.application.identite.limite-debit-compte-moins-tentative-duree",
                        "Une limite de débit compte au moins une tentative sur une durée positive.");
            }
        }
    }

    private final CompteurDeTentatives compteur;
    private final Limite parAdresse;
    private final Limite parIdentifiant;

    public FreinDesTentatives(CompteurDeTentatives compteur, Limite parAdresse, Limite parIdentifiant) {
        this.compteur = compteur;
        this.parAdresse = parAdresse;
        this.parIdentifiant = parIdentifiant;
    }

    /**
     * Admet ou refuse une tentative.
     *
     * <p>Les deux compteurs avancent à chaque tentative, admise ou non : sinon, il suffirait
     * d'alterner les cibles pour que l'un des deux ne voie jamais rien.
     *
     * @param identifiant vide quand la tentative ne vise pas encore un compte (départ de fédération)
     * @throws TropDeTentatives si l'une des deux limites est atteinte
     */
    public void exiger(String adresse, String identifiant) {
        Optional<Duration> attenteAdresse = compteur.consommer("adresse:" + normaliser(adresse),
                parAdresse.tentatives(), parAdresse.fenetre());
        Optional<Duration> attenteIdentifiant = identifiant == null || identifiant.isBlank()
                ? Optional.empty()
                : compteur.consommer("identifiant:" + normaliser(identifiant), parIdentifiant.tentatives(),
                        parIdentifiant.fenetre());
        Optional<Duration> attente = attenteAdresse.isPresent() ? attenteAdresse : attenteIdentifiant;
        if (attente.isPresent()) {
            throw new TropDeTentatives(attente.get());
        }
    }

    private static String normaliser(String valeur) {
        return valeur == null ? "" : valeur.strip().toLowerCase(Locale.ROOT);
    }
}
