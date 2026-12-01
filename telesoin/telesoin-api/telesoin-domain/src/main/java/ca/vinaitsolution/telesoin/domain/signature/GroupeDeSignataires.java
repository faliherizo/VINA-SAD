package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Le groupe à qui une étape du circuit de signature est confiée (addenda 1 Q25, ADR-0173) : un rôle
 * d'établissement (code de rôle, DYN-04) ou une équipe de la structure organisationnelle (son identifiant).
 *
 * <p>L'appartenance se lit au moment de l'acte, jamais à la publication de la matrice : un rôle retiré ou une
 * équipe quittée hier ne permet plus de signer aujourd'hui.
 */
public record GroupeDeSignataires(Nature nature, String code) {

    private static final Pattern CODE_DE_ROLE = Pattern.compile("[A-Z][A-Z0-9_]{1,39}");
    private static final Pattern IDENTIFIANT_D_EQUIPE =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    /** Les deux sortes de groupe : liste fermée, propre au code — quels groupes existent se configure ailleurs. */
    public enum Nature {
        /** Les personnes qui tiennent ce rôle d'établissement. */
        ROLE(CODE_DE_ROLE) {
            @Override
            Optional<Intervenant.Role> qualiteDe(Intervenant intervenant, String code) {
                return intervenant.role(code);
            }

            @Override
            AccesRefuse refus(Etape etape, String code) {
                return new AccesRefuse("refus.domaine.signature.circuit.hors-du-role",
                        "La {{etape}} de ce document revient au rôle « {{groupe}} », que vous ne tenez pas.",
                        ParametreDeRefus.texte("etape", Etape.nom(etape)), ParametreDeRefus.texte("groupe", code));
            }
        },
        /** Les membres de cette équipe. */
        EQUIPE(IDENTIFIANT_D_EQUIPE) {
            @Override
            Optional<Intervenant.Role> qualiteDe(Intervenant intervenant, String code) {
                return intervenant.equipe(code).map(equipe -> new Intervenant.Role(equipe.identifiant(),
                        equipe.libelle()));
            }

            @Override
            AccesRefuse refus(Etape etape, String code) {
                return new AccesRefuse("refus.domaine.signature.circuit.hors-de-l-equipe",
                        "La {{etape}} de ce document revient à l'équipe « {{groupe}} », dont vous n'êtes pas membre.",
                        ParametreDeRefus.texte("etape", Etape.nom(etape)), ParametreDeRefus.texte("groupe", code));
            }
        };

        private final Pattern format;

        Nature(Pattern format) {
            this.format = format;
        }

        abstract Optional<Intervenant.Role> qualiteDe(Intervenant intervenant, String code);

        abstract AccesRefuse refus(Etape etape, String code);
    }

    public GroupeDeSignataires {
        if (nature == null) {
            throw new RegleMetierViolee("refus.domaine.signature.circuit.groupe-sans-nature",
                    "Une étape du circuit est confiée à un rôle ou à une équipe.");
        }
        code = code == null ? "" : code.strip();
        if (!nature.format.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.circuit.groupe-invalide",
                    "Groupe de signataires invalide : « {{groupe}} ».", ParametreDeRefus.texte("groupe", code));
        }
    }

    public static GroupeDeSignataires role(String code) {
        return new GroupeDeSignataires(Nature.ROLE, code);
    }

    public static GroupeDeSignataires equipe(String identifiant) {
        return new GroupeDeSignataires(Nature.EQUIPE, identifiant);
    }

    /** Vrai si cette personne fait partie du groupe maintenant. */
    public boolean comprend(Intervenant intervenant) {
        return nature.qualiteDe(intervenant, code).isPresent();
    }

    /** La qualité sous laquelle cette personne signe pour le groupe, ou le refus qui dit pourquoi elle ne le peut. */
    Signataire signataire(Intervenant intervenant, Etape etape) {
        return intervenant.auTitreDe(nature.qualiteDe(intervenant, code).orElseThrow(() -> nature.refus(etape, code)));
    }
}
