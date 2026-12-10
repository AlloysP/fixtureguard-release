package dev.fixtureguard.core.detector;

final class FrenchPhoneNumberPlan {
    /*
     * Reviewed implementation-time category snapshot.
     * Source: ARCEP, La numérotation, updated 2026-01-29:
     * https://www.arcep.fr/la-regulation/grands-dossiers-thematiques-transverses/la-numerotation.html
     * Source: ARCEP, Numéros surtaxés : comprendre les numéros de services à valeur ajoutée:
     * https://www.arcep.fr/demarches-et-services/utilisateurs/les-numeros-08-et-les-numeros-courts.html
     * Sources accessed 2026-07-21. The bounded policy admits ordinary categories
     * 01 through 06, 073 through 079, and 09; it excludes 08 service/value-added
     * numbers, short service numbers, and extended 0700 M2M numbers. Category
     * eligibility is an offline syntax policy, not allocation or reachability evidence.
     */
    private FrenchPhoneNumberPlan() {}

    static boolean isEligible(int firstNationalSignificantDigit, int secondDigit) {
        return firstNationalSignificantDigit >= 1 && firstNationalSignificantDigit <= 6
                || firstNationalSignificantDigit == 7
                        && secondDigit >= 3
                        && secondDigit <= 9
                || firstNationalSignificantDigit == 9;
    }
}
