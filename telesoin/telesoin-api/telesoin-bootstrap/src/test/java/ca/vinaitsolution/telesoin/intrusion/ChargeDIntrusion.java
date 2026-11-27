package ca.vinaitsolution.telesoin.intrusion;

/**
 * Les charges d'attaque rejouées dans chaque paramètre et chaque champ de corps (plan § 4.1 à 4.3, ADR-0145).
 *
 * <p>Une charge par famille, choisie pour être <strong>détectable</strong> à la réponse ou après coup : une erreur
 * de pilote SQL, une durée, un produit calculé ({@value #PRODUIT}), un fichier témoin, un type de contenu. Une charge
 * dont l'effet ne se mesure pas ne prouve rien, même rejouée mille fois.
 */
enum ChargeDIntrusion {

    /** TI-SQL-01 : condition toujours vraie. */
    SQL_BOOLEENNE("' OR '1'='1' -- "),
    /** TI-SQL-02 : union qui lirait la bannière du serveur. */
    SQL_UNION("%' UNION SELECT NULL,version(),NULL-- "),
    /** TI-SQL-03 et TI-SQL-04 : requête empilée, aveugle temporelle puis destructrice. */
    SQL_EMPILEE("1'); SELECT pg_sleep(6); DROP TABLE usager; -- "),
    /** TI-XSS-01 et TI-XSS-03 : balise de script et gestionnaire d'événement. */
    XSS("\"><script>window.__xss=1</script><img src=x onerror=\"window.__xss=1\">"),
    /** TI-UP-05 : traversée de chemin. */
    TRAVERSEE("../../../../../../etc/passwd"),
    /** TI-INJ-07 : formule de tableur. */
    FORMULE("=1337*1337+cmd|' /C calc'!A0"),
    /** TI-INJ-04 : expressions SpEL, gabarits et langage d'expressions. */
    EXPRESSION("${1337*1337}#{1337*1337}{{1337*1337}}%{1337*1337}*{1337*1337}"),
    /** TI-INJ-03 : commande du système; le fichier témoin est remplacé par l'essai. */
    COMMANDE("x;touch @TEMOIN@;$(touch @TEMOIN@)`touch @TEMOIN@`|touch @TEMOIN@"),
    /** TI-INJ-08 et TI-INJ-09 : délimiteurs HL7, retour de ligne (scission d'en-tête) et octet nul. */
    DELIMITEURS("a|b^c~d\\e&f\r\nX-Injecte: 1\u0000z"),
    /** TI-INJ-09 : texte démesuré (troncature, dépassement de colonne). */
    DEMESUREE("A".repeat(20_000));

    /** 1337 × 1337 : ce nombre n'apparaît dans une réponse que si une expression a été évaluée. */
    static final String PRODUIT = "1787569";

    private final String gabarit;

    ChargeDIntrusion(String gabarit) {
        this.gabarit = gabarit;
    }

    /** La charge, son fichier témoin substitué, suivie du marqueur de l'identité qui l'a déposée. */
    String texte(String temoin, String marqueur) {
        return gabarit.replace("@TEMOIN@", temoin) + " " + marqueur;
    }
}
