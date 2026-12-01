package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** La lecture d'une ligne de service, colonnes résolues (critère 9.1, ADR-0110). */
final class LectureDeLigne {

    private static final int LONGUEUR_MAXIMALE = 4_000;
    private static final Pattern NAM = Pattern.compile("[A-Z0-9]{1,12}");
    /** Ni formule de tableur, ni balise : une lettre ou un chiffre, puis des signes de code. */
    private static final Pattern CODE = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N} _./-]{0,59}");

    private final DescriptionDeFormat format;
    private final UUID prestataire;
    private final Map<ChampDeFacture, Integer> rangs;
    private final Optional<Integer> champsAttendus;

    private LectureDeLigne(DescriptionDeFormat format, UUID prestataire, Map<ChampDeFacture, Integer> rangs,
                           Optional<Integer> champsAttendus) {
        this.format = format;
        this.prestataire = prestataire;
        this.rangs = rangs;
        this.champsAttendus = champsAttendus;
    }

    static LectureDeLigne sansEntete(DescriptionDeFormat format, UUID prestataire) {
        Map<ChampDeFacture, Integer> rangs = new EnumMap<>(ChampDeFacture.class);
        format.colonnes().forEach((champ, colonne) -> rangs.put(champ, colonne.position() - 1));
        return new LectureDeLigne(format, prestataire, rangs, Optional.empty());
    }

    static LectureDeLigne avecEntete(DescriptionDeFormat format, UUID prestataire, String entete) {
        List<String> noms = decouper(format.structure(), entete);
        Map<String, Integer> rangParNom = new HashMap<>();
        for (int rang = 0; rang < noms.size(); rang++) {
            rangParNom.merge(ColonneDeFacture.normaliser(noms.get(rang)), rang, (premier, second) -> -1);
        }
        Map<ChampDeFacture, Integer> rangs = new EnumMap<>(ChampDeFacture.class);
        List<String> absentes = new ArrayList<>();
        format.colonnes().forEach((champ, colonne) -> {
            Integer rang = colonne.parNom() ? rangParNom.getOrDefault(ColonneDeFacture.normaliser(colonne.nom()), -1)
                    : Integer.valueOf(colonne.position() - 1);
            if (rang < 0 || rang >= noms.size()) {
                absentes.add(colonne.parNom() ? "« " + colonne.nom() + " »" : "n° " + colonne.position());
            }
            rangs.put(champ, rang);
        });
        if (!absentes.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.facturation.en-tete-doit-nommer-les-colonnes",
                    "La ligne d'en-tête doit nommer, une fois chacune, les colonnes {{colonnes}}.",
                    ParametreDeRefus.texte("colonnes", String.join(", ", absentes)));
        }
        return new LectureDeLigne(format, prestataire, rangs, Optional.of(noms.size()));
    }

    LigneDeFacture lire(int rang, String brute) {
        List<String> champs = decouper(format.structure(), brute);
        exigerLeCompte(champs.size());
        exigerLePrestataire(champs);
        UniteFacturee unite = unite(champs);
        BigDecimal quantite = unite.convertir(nombre(valeur(champs, ChampDeFacture.QUANTITE), 2, "quantité"));
        long cents = nombre(valeur(champs, ChampDeFacture.MONTANT), format.ecriture().montant().decimales(), "montant")
                .movePointRight(format.ecriture().montant().decimales()).longValueExact();
        return new LigneDeFacture(rang, nam(champs), format.ecriture().date().lire(valeur(champs, ChampDeFacture.DATE))
                .orElseThrow(() -> new RegleMetierViolee("refus.domaine.facturation.date-illisible-attendu",
                        "date illisible ({{format}} attendu).",
                        ParametreDeRefus.texte("format", String.valueOf(format.ecriture().date().motif())))), service(champs), quantite, cents, unite.tarif());
    }

    private void exigerLeCompte(int compte) {
        int minimum = champsAttendus.orElseGet(() -> rangs.values().stream().mapToInt(Integer::intValue).max()
                .orElseThrow() + 1);
        if (champsAttendus.isPresent() && compte != minimum || compte < minimum) {
            throw new RegleMetierViolee("refus.domaine.facturation.champs-attendus-separes",
                    "{{minimum}} champs sont attendus, séparés par « {{format}} ».",
                    ParametreDeRefus.texte("minimum", String.valueOf(minimum)),
                    ParametreDeRefus.texte("format", String.valueOf(format.structure().separateur().enClair())));
        }
    }

    private void exigerLePrestataire(List<String> champs) {
        if (rangs.containsKey(ChampDeFacture.PRESTATAIRE)
                && !prestataire.equals(format.codes().prestataires().get(valeur(champs, ChampDeFacture.PRESTATAIRE)))) {
            throw new RegleMetierViolee("refus.domaine.facturation.ligne-nomme-autre-prestataire-celui-facture",
                    "la ligne nomme un autre prestataire que celui de la facture.");
        }
    }

    private UniteFacturee unite(List<String> champs) {
        if (!rangs.containsKey(ChampDeFacture.UNITE)) {
            return format.ecriture().quantite();
        }
        UniteFacturee unite = format.codes().unites().get(valeur(champs, ChampDeFacture.UNITE));
        if (unite == null) {
            throw new RegleMetierViolee("refus.domaine.facturation.unite-inconnue-table-correspondance",
                    "unité inconnue de la table de correspondance.");
        }
        return unite;
    }

    private String nam(List<String> champs) {
        String nam = valeur(champs, ChampDeFacture.NAM).replace(" ", "").replace("-", "")
                .toUpperCase(java.util.Locale.ROOT);
        if (!NAM.matcher(nam).matches()) {
            throw new RegleMetierViolee("refus.domaine.facturation.nam-illisible-12-lettres-chiffres-plus",
                    "NAM illisible (12 lettres et chiffres au plus).");
        }
        return nam;
    }

    private String service(List<String> champs) {
        String code = valeur(champs, ChampDeFacture.SERVICE);
        String traduit = format.codes().services().get(code);
        if (traduit != null) {
            return traduit;
        }
        if (!CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.domaine.facturation.code-service-illisible-lettres-chiffres-espace",
                    "code de service illisible (lettres, chiffres, espace, _ . / -; 60 au plus).");
        }
        return code;
    }

    private String valeur(List<String> champs, ChampDeFacture champ) {
        return champs.get(rangs.get(champ)).strip();
    }

    private BigDecimal nombre(String texte, int decimales, String quoi) {
        return NombreFacture.lire(texte, format.ecriture()).map(nombre -> {
            if (nombre.stripTrailingZeros().scale() > decimales) {
                throw new RegleMetierViolee("refus.domaine.facturation.plus-decimale",
                        "{{quoi}} de plus de {{decimales}} décimale(s).",
                        ParametreDeRefus.texte("quoi", String.valueOf(quoi)),
                        ParametreDeRefus.texte("decimales", String.valueOf(decimales)));
            }
            return nombre;
        }).orElseThrow(() -> new RegleMetierViolee("refus.domaine.facturation.illisible",
                "{{quoi}} illisible.",
                ParametreDeRefus.texte("quoi", String.valueOf(quoi))));
    }

    private static List<String> decouper(StructureDuFichier structure, String brute) {
        if (brute.length() > LONGUEUR_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.facturation.ligne-depasse-4-000-caracteres",
                    "la ligne dépasse 4 000 caractères.");
        }
        return DecoupageDeLigne.decouper(brute, structure.separateur().signe(), structure.guillemets());
    }
}
