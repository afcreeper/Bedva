package dev.bedva.core.resourcepack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A bounded expression interpreter for a documented subset of Bedrock Molang.
 *
 * <p>Supported syntax: numeric literals, dotted identifiers, parentheses,
 * unary + - !, arithmetic (+ - * / % ^), comparisons, equality, logical
 * && and ||, ternary expressions, and function calls. Built-in math
 * functions are provided under the math namespace. This is deliberately
 * not advertised as full Molang compatibility.</p>
 */
public final class MolangExpressionInterpreter {
    private static final int MAX_SOURCE_LENGTH = 16_384;
    private static final int MAX_TOKENS = 4_096;
    private static final int MAX_PARSE_DEPTH = 128;
    private static final int MAX_EVALUATION_STEPS = 100_000;

    public CompiledExpression compile(String source) {
        if (source == null) throw new IllegalArgumentException("source must not be null");
        if (source.length() > MAX_SOURCE_LENGTH) {
            throw new MolangException("Expression exceeds " + MAX_SOURCE_LENGTH + " characters", 0);
        }
        Parser parser = new Parser(source);
        Node root = parser.parse();
        return new CompiledExpression(source, root);
    }

    public double evaluate(String source, Context context) {
        return compile(source).evaluate(context);
    }

    public static final class CompiledExpression {
        private final String source;
        private final Node root;

        private CompiledExpression(String source, Node root) {
            this.source = source;
            this.root = root;
        }

        public String getSource() { return source; }

        public double evaluate(Context context) {
            if (context == null) throw new IllegalArgumentException("context must not be null");
            return root.evaluate(new Evaluation(context));
        }
    }

    /** Mutable input environment; create one per entity/render evaluation. */
    public static final class Context {
        private final Map<String, Double> variables = new LinkedHashMap<String, Double>();
        private final Map<String, MolangFunction> functions =
                new LinkedHashMap<String, MolangFunction>();

        public Context setVariable(String name, double value) {
            validateName(name);
            variables.put(name.toLowerCase(Locale.ROOT), value);
            return this;
        }

        public Context registerFunction(String name, MolangFunction function) {
            validateName(name);
            if (function == null) throw new IllegalArgumentException("function must not be null");
            functions.put(name.toLowerCase(Locale.ROOT), function);
            return this;
        }

        private static void validateName(String name) {
            if (name == null || !name.matches("[A-Za-z_][A-Za-z0-9_.]*")) {
                throw new IllegalArgumentException("Invalid Molang name: " + name);
            }
        }
    }

    /** Custom functions receive evaluated numeric arguments. */
    public interface MolangFunction {
        double apply(double[] arguments);
    }

    public static final class MolangException extends RuntimeException {
        private final int position;

        public MolangException(String message, int position) {
            super(message + " (at character " + position + ")");
            this.position = position;
        }

        public int getPosition() { return position; }
    }

    private interface Node {
        double evaluate(Evaluation evaluation);
    }

    private static final class Evaluation {
        private final Context context;
        private int steps;

        private Evaluation(Context context) { this.context = context; }

        private void step(int position) {
            if (++steps > MAX_EVALUATION_STEPS) {
                throw new MolangException("Evaluation step limit exceeded", position);
            }
        }

        private double variable(String name) {
            Double value = context.variables.get(name.toLowerCase(Locale.ROOT));
            if (value != null) return value.doubleValue();
            if ("true".equalsIgnoreCase(name)) return 1.0;
            if ("false".equalsIgnoreCase(name)) return 0.0;
            if ("math.pi".equalsIgnoreCase(name)) return Math.PI;
            if ("math.e".equalsIgnoreCase(name)) return Math.E;
            // Molang-style context variables are supplied by the game adapter.
            return 0.0;
        }

        private double call(String name, double[] args, int position) {
            step(position);
            String key = name.toLowerCase(Locale.ROOT);
            MolangFunction custom = context.functions.get(key);
            if (custom != null) return custom.apply(args);
            if (!key.startsWith("math.")) {
                throw new MolangException("Unsupported function '" + name + "'", position);
            }
            String function = key.substring(5);
            switch (function) {
                case "abs": requireArgs(name, args, 1, position); return Math.abs(args[0]);
                case "acos": requireArgs(name, args, 1, position); return Math.acos(args[0]);
                case "asin": requireArgs(name, args, 1, position); return Math.asin(args[0]);
                case "atan": requireArgs(name, args, 1, position); return Math.atan(args[0]);
                case "ceil": requireArgs(name, args, 1, position); return Math.ceil(args[0]);
                case "cos": requireArgs(name, args, 1, position); return Math.cos(args[0]);
                case "exp": requireArgs(name, args, 1, position); return Math.exp(args[0]);
                case "floor": requireArgs(name, args, 1, position); return Math.floor(args[0]);
                case "ln": requireArgs(name, args, 1, position); return Math.log(args[0]);
                case "log": requireArgs(name, args, 1, position); return Math.log10(args[0]);
                case "max": requireAtLeast(name, args, 1, position); return aggregate(args, true);
                case "min": requireAtLeast(name, args, 1, position); return aggregate(args, false);
                case "mod": requireArgs(name, args, 2, position); return args[0] % args[1];
                case "pow": requireArgs(name, args, 2, position); return Math.pow(args[0], args[1]);
                case "round": requireArgs(name, args, 1, position); return Math.floor(args[0] + 0.5);
                case "sin": requireArgs(name, args, 1, position); return Math.sin(args[0]);
                case "sqrt": requireArgs(name, args, 1, position); return Math.sqrt(args[0]);
                case "tan": requireArgs(name, args, 1, position); return Math.tan(args[0]);
                case "clamp":
                    requireArgs(name, args, 3, position);
                    return Math.max(args[1], Math.min(args[2], args[0]));
                case "lerp":
                    requireArgs(name, args, 3, position);
                    return args[0] + (args[1] - args[0]) * args[2];
                case "hermite_blend":
                    requireArgs(name, args, 1, position);
                    double t = Math.max(0.0, Math.min(1.0, args[0]));
                    return t * t * (3.0 - 2.0 * t);
                default:
                    throw new MolangException("Unsupported function '" + name + "'", position);
            }
        }

        private static double aggregate(double[] args, boolean maximum) {
            double result = args[0];
            for (int i = 1; i < args.length; i++) {
                result = maximum ? Math.max(result, args[i]) : Math.min(result, args[i]);
            }
            return result;
        }

        private static void requireArgs(String name, double[] args, int count, int position) {
            if (args.length != count) {
                throw new MolangException(name + " expects " + count + " argument(s)", position);
            }
        }

        private static void requireAtLeast(String name, double[] args, int count, int position) {
            if (args.length < count) {
                throw new MolangException(name + " expects at least " + count + " argument(s)", position);
            }
        }
    }

    private enum Type {
        NUMBER, IDENTIFIER, PLUS, MINUS, STAR, SLASH, PERCENT, CARET,
        LPAREN, RPAREN, COMMA, QUESTION, COLON,
        BANG, LT, LTE, GT, GTE, EQ, NEQ, AND, OR, END
    }

    private static final class Token {
        private final Type type;
        private final String text;
        private final double number;
        private final int position;

        private Token(Type type, String text, double number, int position) {
            this.type = type;
            this.text = text;
            this.number = number;
            this.position = position;
        }
    }

    private static final class Lexer {
        private final String source;
        private int cursor;
        private final List<Token> tokens = new ArrayList<Token>();

        private Lexer(String source) { this.source = source; }

        private List<Token> tokenize() {
            while (cursor < source.length()) {
                char c = source.charAt(cursor);
                if (Character.isWhitespace(c)) { cursor++; continue; }
                int start = cursor;
                if (Character.isDigit(c) || (c == '.' && cursor + 1 < source.length()
                        && Character.isDigit(source.charAt(cursor + 1)))) {
                    number();
                } else if (Character.isLetter(c) || c == '_') {
                    identifier();
                } else {
                    switch (c) {
                        case '+': add(Type.PLUS, start, 1); break;
                        case '-': add(Type.MINUS, start, 1); break;
                        case '*': add(Type.STAR, start, 1); break;
                        case '/': add(Type.SLASH, start, 1); break;
                        case '%': add(Type.PERCENT, start, 1); break;
                        case '^': add(Type.CARET, start, 1); break;
                        case '(': add(Type.LPAREN, start, 1); break;
                        case ')': add(Type.RPAREN, start, 1); break;
                        case ',': add(Type.COMMA, start, 1); break;
                        case '?': add(Type.QUESTION, start, 1); break;
                        case ':': add(Type.COLON, start, 1); break;
                        case '!':
                            if (peek('=')) add(Type.NEQ, start, 2);
                            else add(Type.BANG, start, 1);
                            break;
                        case '<':
                            if (peek('=')) add(Type.LTE, start, 2);
                            else add(Type.LT, start, 1);
                            break;
                        case '>':
                            if (peek('=')) add(Type.GTE, start, 2);
                            else add(Type.GT, start, 1);
                            break;
                        case '=':
                            if (peek('=')) add(Type.EQ, start, 2);
                            else throw error("Use '==' for equality", start);
                            break;
                        case '&':
                            if (peek('&')) add(Type.AND, start, 2);
                            else throw error("Expected '&&'", start);
                            break;
                        case '|':
                            if (peek('|')) add(Type.OR, start, 2);
                            else throw error("Expected '||'", start);
                            break;
                        default: throw error("Unexpected character '" + c + "'", start);
                    }
                }
                if (tokens.size() > MAX_TOKENS) throw error("Token limit exceeded", start);
            }
            tokens.add(new Token(Type.END, "", 0.0, cursor));
            return tokens;
        }

        private boolean peek(char expected) {
            return cursor + 1 < source.length() && source.charAt(cursor + 1) == expected;
        }

        private void add(Type type, int start, int length) {
            cursor += length;
            tokens.add(new Token(type, source.substring(start, cursor), 0.0, start));
        }

        private void identifier() {
            int start = cursor++;
            while (cursor < source.length()) {
                char c = source.charAt(cursor);
                if (Character.isLetterOrDigit(c) || c == '_' || c == '.') cursor++;
                else break;
            }
            String value = source.substring(start, cursor);
            if (value.endsWith(".") || value.contains("..")) {
                throw error("Malformed identifier", start);
            }
            tokens.add(new Token(Type.IDENTIFIER, value, 0.0, start));
        }

        private void number() {
            int start = cursor;
            boolean digits = false;
            while (cursor < source.length() && Character.isDigit(source.charAt(cursor))) {
                cursor++; digits = true;
            }
            if (cursor < source.length() && source.charAt(cursor) == '.') {
                cursor++;
                while (cursor < source.length() && Character.isDigit(source.charAt(cursor))) {
                    cursor++; digits = true;
                }
            }
            if (!digits) throw error("Invalid number", start);
            if (cursor < source.length() && (source.charAt(cursor) == 'e'
                    || source.charAt(cursor) == 'E')) {
                int exponent = cursor++;
                if (cursor < source.length() && (source.charAt(cursor) == '+'
                        || source.charAt(cursor) == '-')) cursor++;
                int exponentDigits = cursor;
                while (cursor < source.length() && Character.isDigit(source.charAt(cursor))) cursor++;
                if (exponentDigits == cursor) throw error("Invalid exponent", exponent);
            }
            String value = source.substring(start, cursor);
            try {
                tokens.add(new Token(Type.NUMBER, value, Double.parseDouble(value), start));
            } catch (NumberFormatException exception) {
                throw error("Invalid numeric literal", start);
            }
        }

        private static MolangException error(String message, int position) {
            return new MolangException(message, position);
        }
    }

    private static final class Parser {
        private final List<Token> tokens;
        private int cursor;
        private int depth;

        private Parser(String source) { this.tokens = new Lexer(source).tokenize(); }

        private Node parse() {
            Node result = conditional();
            if (!check(Type.END)) throw error("Unexpected token '" + current().text + "'");
            return result;
        }

        private Node conditional() {
            enter();
            try {
                Node condition = or();
                if (match(Type.QUESTION)) {
                    Token operator = previous();
                    Node yes = conditional();
                    consume(Type.COLON, "Expected ':' in conditional expression");
                    Node no = conditional();
                    return new ConditionalNode(condition, yes, no, operator.position);
                }
                return condition;
            } finally { depth--; }
        }

        private Node or() {
            Node node = and();
            while (match(Type.OR)) node = new BinaryNode(previous(), node, and());
            return node;
        }

        private Node and() {
            Node node = equality();
            while (match(Type.AND)) node = new BinaryNode(previous(), node, equality());
            return node;
        }

        private Node equality() {
            Node node = comparison();
            while (match(Type.EQ, Type.NEQ)) node = new BinaryNode(previous(), node, comparison());
            return node;
        }

        private Node comparison() {
            Node node = term();
            while (match(Type.LT, Type.LTE, Type.GT, Type.GTE)) {
                node = new BinaryNode(previous(), node, term());
            }
            return node;
        }

        private Node term() {
            Node node = factor();
            while (match(Type.PLUS, Type.MINUS)) node = new BinaryNode(previous(), node, factor());
            return node;
        }

        private Node factor() {
            Node node = power();
            while (match(Type.STAR, Type.SLASH, Type.PERCENT)) {
                node = new BinaryNode(previous(), node, power());
            }
            return node;
        }

        private Node power() {
            Node node = unary();
            if (match(Type.CARET)) node = new BinaryNode(previous(), node, power());
            return node;
        }

        private Node unary() {
            if (match(Type.PLUS, Type.MINUS, Type.BANG)) {
                Token operator = previous();
                return new UnaryNode(operator, unary());
            }
            return primary();
        }

        private Node primary() {
            if (match(Type.NUMBER)) {
                Token number = previous();
                return new NumberNode(number);
            }
            if (match(Type.IDENTIFIER)) {
                Token identifier = previous();
                if (match(Type.LPAREN)) {
                    List<Node> arguments = new ArrayList<Node>();
                    if (!check(Type.RPAREN)) {
                        do { arguments.add(conditional()); } while (match(Type.COMMA));
                    }
                    consume(Type.RPAREN, "Expected ')' after function arguments");
                    return new FunctionNode(identifier, arguments);
                }
                return new VariableNode(identifier);
            }
            if (match(Type.LPAREN)) {
                Node node = conditional();
                consume(Type.RPAREN, "Expected ')' after expression");
                return node;
            }
            throw error("Expected a number, identifier, or '('");
        }

        private boolean match(Type... types) {
            for (Type type : types) {
                if (check(type)) { cursor++; return true; }
            }
            return false;
        }
        private boolean check(Type type) { return current().type == type; }
        private Token consume(Type type, String message) {
            if (check(type)) return tokens.get(cursor++);
            throw error(message);
        }
        private Token current() { return tokens.get(cursor); }
        private Token previous() { return tokens.get(cursor - 1); }
        private MolangException error(String message) {
            return new MolangException(message, current().position);
        }
        private void enter() {
            if (++depth > MAX_PARSE_DEPTH) throw error("Parser nesting limit exceeded");
        }
    }

    private static final class NumberNode implements Node {
        private final Token token;
        private NumberNode(Token token) { this.token = token; }
        public double evaluate(Evaluation evaluation) {
            evaluation.step(token.position);
            return token.number;
        }
    }

    private static final class VariableNode implements Node {
        private final Token token;
        private VariableNode(Token token) { this.token = token; }
        public double evaluate(Evaluation evaluation) {
            evaluation.step(token.position);
            return evaluation.variable(token.text);
        }
    }

    private static final class FunctionNode implements Node {
        private final Token token;
        private final List<Node> arguments;
        private FunctionNode(Token token, List<Node> arguments) {
            this.token = token;
            this.arguments = Collections.unmodifiableList(new ArrayList<Node>(arguments));
        }
        public double evaluate(Evaluation evaluation) {
            double[] values = new double[arguments.size()];
            for (int i = 0; i < values.length; i++) values[i] = arguments.get(i).evaluate(evaluation);
            return evaluation.call(token.text, values, token.position);
        }
    }

    private static final class UnaryNode implements Node {
        private final Token operator;
        private final Node operand;
        private UnaryNode(Token operator, Node operand) { this.operator = operator; this.operand = operand; }
        public double evaluate(Evaluation evaluation) {
            evaluation.step(operator.position);
            double value = operand.evaluate(evaluation);
            switch (operator.type) {
                case PLUS: return value;
                case MINUS: return -value;
                case BANG: return truthy(value) ? 0.0 : 1.0;
                default: throw new AssertionError(operator.type);
            }
        }
    }

    private static final class BinaryNode implements Node {
        private final Token operator;
        private final Node left;
        private final Node right;
        private BinaryNode(Token operator, Node left, Node right) {
            this.operator = operator; this.left = left; this.right = right;
        }
        public double evaluate(Evaluation evaluation) {
            evaluation.step(operator.position);
            double a = left.evaluate(evaluation);
            if (operator.type == Type.AND && !truthy(a)) return 0.0;
            if (operator.type == Type.OR && truthy(a)) return 1.0;
            double b = right.evaluate(evaluation);
            switch (operator.type) {
                case PLUS: return a + b;
                case MINUS: return a - b;
                case STAR: return a * b;
                case SLASH: return a / b;
                case PERCENT: return a % b;
                case CARET: return Math.pow(a, b);
                case LT: return a < b ? 1.0 : 0.0;
                case LTE: return a <= b ? 1.0 : 0.0;
                case GT: return a > b ? 1.0 : 0.0;
                case GTE: return a >= b ? 1.0 : 0.0;
                case EQ: return a == b ? 1.0 : 0.0;
                case NEQ: return a != b ? 1.0 : 0.0;
                case AND: return truthy(b) ? 1.0 : 0.0;
                case OR: return truthy(b) ? 1.0 : 0.0;
                default: throw new AssertionError(operator.type);
            }
        }
    }

    private static final class ConditionalNode implements Node {
        private final Node condition, yes, no;
        private final int position;
        private ConditionalNode(Node condition, Node yes, Node no, int position) {
            this.condition = condition; this.yes = yes; this.no = no; this.position = position;
        }
        public double evaluate(Evaluation evaluation) {
            evaluation.step(position);
            return truthy(condition.evaluate(evaluation)) ? yes.evaluate(evaluation) : no.evaluate(evaluation);
        }
    }

    private static boolean truthy(double value) {
        return value != 0.0 && !Double.isNaN(value);
    }
}
