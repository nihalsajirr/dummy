package com.dummy.assistant.cognition;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Arithmetic by recursive descent. Each operation is recorded as a separate step. */
public final class Calculator {
    private final List<String> tokens;
    private int at;
    private int depth;
    public final List<String> steps = new ArrayList<String>();

    private Calculator(List<String> tokens) { this.tokens = tokens; }

    public static final class Result {
        public String value;
        public String error;
        public List<String> steps;
    }

    /** Returns null when the text is not a calculation. */
    public static Result tryCalculate(String text) {
        String s = text.toLowerCase(Locale.ROOT)
                .replaceAll("^\\s*(what is|what's|whats|calculate|solve|compute|how much is)\\s+", "")
                .replaceAll("[?=.\\s]+$", "")
                .replace("multiplied by", "*").replace("divided by", "/")
                .replace("plus", "+").replace("minus", "-").replace("times", "*")
                .replace("×", "*").replace("÷", "/")
                .replaceAll("(?<=\\d)\\s*x\\s*(?=\\d)", "*");
        if (!s.matches("[\\d\\s.+*/()\\-]+") || !s.matches(".*\\d.*[+*/\\-].*\\d.*")) return null;
        List<String> t = new ArrayList<String>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d+(\\.\\d+)?|[+*/()\\-]").matcher(s);
        while (m.find()) t.add(m.group());
        Result r = new Result();
        if (t.size() > 100) { r.error = "that expression is too long for me"; return r; }
        Calculator c = new Calculator(t);
        try {
            double v = c.sum();
            if (c.at != t.size()) return null;
            if (Double.isInfinite(v) || Double.isNaN(v)) r.error = "the result is too large to represent";
            else r.value = number(v);
        } catch (ArithmeticException e) {
            r.error = e.getMessage();
        } catch (RuntimeException e) {
            r.error = "the expression is incomplete or unbalanced";
        }
        r.steps = c.steps;
        return r;
    }

    private double sum() {
        double v = product();
        while (at < tokens.size() && (peek().equals("+") || peek().equals("-"))) {
            String op = tokens.get(at++);
            double b = product();
            v = step(v, op, b, op.equals("+") ? v + b : v - b);
        }
        return v;
    }

    private double product() {
        double v = atom();
        while (at < tokens.size() && (peek().equals("*") || peek().equals("/"))) {
            String op = tokens.get(at++);
            double b = atom();
            if (op.equals("/") && b == 0) throw new ArithmeticException("division by zero has no value");
            v = step(v, op.equals("*") ? "×" : "÷", b, op.equals("*") ? v * b : v / b);
        }
        return v;
    }

    private double atom() {
        String t = tokens.get(at++);
        if (t.equals("-")) return -atom();
        if (t.equals("(")) {
            if (++depth > 30) throw new ArithmeticException("too many nested brackets");
            double v = sum();
            if (!tokens.get(at++).equals(")")) throw new IllegalStateException();
            depth--;
            return v;
        }
        return Double.parseDouble(t);
    }

    private String peek() { return tokens.get(at); }

    private double step(double a, String op, double b, double result) {
        steps.add(number(a) + " " + op + " " + number(b) + " = " + number(result));
        return result;
    }

    static String number(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) return String.valueOf((long) v);
        String s = String.format(Locale.ROOT, "%.10g", v);
        return s.contains("e") ? s : s.replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
