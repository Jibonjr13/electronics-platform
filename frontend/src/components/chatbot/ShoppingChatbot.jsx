
import { useEffect, useRef, useState } from 'react';

import {
    Bot,
    MessageCircle,
    Send,
    X,
    PackageSearch,
    Headset,
    LoaderCircle,
    ExternalLink,
} from 'lucide-react';

import { Link } from 'react-router-dom';

import { useAuth } from '../../context/useAuth';
import axiosClient from '../../api/axiosClient';

const welcome = {
    role: 'assistant',
    text: 'Hello! I can help you find products, compare specifications, check verified stock and prices, explain delivery options, or check your own order status.',
};

function ShoppingChatbot() {
    const { isAuthenticated, user } = useAuth();

    const isCustomer =
        isAuthenticated && user?.roles?.includes('CUSTOMER');

    const [open, setOpen] = useState(false);
    const [messages, setMessages] = useState([welcome]);
    const [message, setMessage] = useState('');
    const [orderNumber, setOrderNumber] = useState('');
    const [showOrderLookup, setShowOrderLookup] = useState(false);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');

    const bottomRef = useRef(null);
    const messageInputRef = useRef(null);

    // Scroll to the latest message.
    useEffect(() => {
        if (open) {
            bottomRef.current?.scrollIntoView({
                behavior: 'smooth',
                block: 'end',
            });
        }
    }, [messages, open]);

    // Close chatbot with Escape key.
    useEffect(() => {
        if (!open) return;

        const handleEscape = (event) => {
            if (event.key === 'Escape') {
                setOpen(false);
            }
        };

        window.addEventListener('keydown', handleEscape);

        return () => {
            window.removeEventListener('keydown', handleEscape);
        };
    }, [open]);

    const sendMessage = async (text = message, options = {}) => {
        const content = text.trim();

        if (!content || loading) return;

        setError('');

        // Keep the current conversation history.
        const history = messages.slice(-8).map((item) => ({
            role: item.role,
            content: item.text,
        }));

        setMessages((current) => [
            ...current,
            {
                role: 'user',
                text: content,
            },
        ]);

        setMessage('');
        setLoading(true);

        try {
            const { data } = await axiosClient.post('/chatbot', {
                message: content,
                orderNumber: options.orderNumber || null,
                requestHandoff: Boolean(options.handoff),
                history,
            });

            setMessages((current) => [
                ...current,
                {
                    role: 'assistant',
                    text: data.reply,
                    products: data.products ?? [],
                    order: data.order,
                    ticketId: data.supportTicketId,
                },
            ]);

            setShowOrderLookup(false);
            setOrderNumber('');
        } catch (requestError) {
            const status = requestError.response?.status;

            setError(
                status === 401
                    ? 'Please sign in with your customer account for private order or support requests.'
                    : requestError.response?.data?.message ||
                          'The assistant is temporarily unavailable. Please try again.'
            );
        } finally {
            setLoading(false);
        }
    };

    const lookupOrder = () => {
        if (!orderNumber.trim() || loading || !isCustomer) return;

        sendMessage(
            `Please check the status of my order ${orderNumber.trim()}.`,
            {
                orderNumber: orderNumber.trim(),
            }
        );
    };

    return (
        <>
            {/* Outside click backdrop */}
            {open && (
                <button
                    type="button"
                    aria-label="Close chatbot"
                    onClick={() => setOpen(false)}
                    className="fixed inset-0 z-1298 cursor-default bg-transparent"
                />
            )}

            {/* Chatbot wrapper: stays above the backdrop */}
            <div className="fixed bottom-20 right-4 z-1299 md:bottom-5 md:right-5">
                {open && (
                    <section
                        aria-label="AI shopping assistant"
                        aria-live="polite"
                        className="mb-3 flex h-[min(650px,calc(100dvh-170px))] w-[min(390px,calc(100vw-32px))] flex-col overflow-hidden rounded-2xl border border-brand-border bg-white shadow-2xl md:h-[min(650px,calc(100vh-110px))]"
                    >
                        {/* Header */}
                        <header className="flex items-center justify-between bg-brand-dark px-4 py-3 text-white">
                            <div className="flex items-center gap-3">
                                <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-brand-orange">
                                    <Bot size={20} />
                                </div>

                                <div>
                                    <h2 className="text-sm font-bold">
                                        Shopping Assistant
                                    </h2>

                                    <p className="text-[10px] text-white/70">
                                        Product help · Orders · Delivery
                                    </p>
                                </div>
                            </div>

                            <button
                                type="button"
                                aria-label="Close chatbot"
                                onClick={() => setOpen(false)}
                                className="rounded-lg p-2 text-white/80 hover:bg-white/10 hover:text-white"
                            >
                                <X size={18} />
                            </button>
                        </header>

                        {/* Messages */}
                        <div className="flex-1 space-y-3 overflow-y-auto bg-[#F8F9FB] p-3">
                            {messages.map((item, index) => (
                                <div
                                    key={`${index}-${item.role}`}
                                    className={`max-w-[92%] rounded-2xl px-3 py-2.5 text-xs leading-5 ${
                                        item.role === 'user'
                                            ? 'ml-auto rounded-br-sm bg-brand-orange text-white'
                                            : 'mr-auto rounded-bl-sm border border-brand-border bg-white text-brand-dark'
                                    }`}
                                >
                                    <p className="whitespace-pre-line">
                                        {item.text}
                                    </p>

                                    {/* Products */}
                                    {item.products?.length > 0 && (
                                        <div className="mt-2 space-y-2">
                                            {item.products
                                                .slice(0, 5)
                                                .map((product) => (
                                                    <Link
                                                        key={product.id}
                                                        to={product.productUrl}
                                                        onClick={() =>
                                                            setOpen(false)
                                                        }
                                                        className="flex items-center gap-2 rounded-lg border border-brand-border p-2 text-brand-dark hover:border-brand-orange"
                                                    >
                                                        {product.imageUrl ? (
                                                            <img
                                                                width={160}
                                                                height={160}
                                                                src={product.imageUrl}
                                                                alt=""
                                                                loading="lazy"
                                                                className="h-10 w-10 rounded object-contain"
                                                            />
                                                        ) : (
                                                            <PackageSearch
                                                                size={22}
                                                                className="text-brand-muted"
                                                            />
                                                        )}

                                                        <span className="min-w-0 flex-1">
                                                            <span className="block line-clamp-2 font-semibold">
                                                                {product.name}
                                                            </span>

                                                            <span className="block text-[10px] text-brand-muted">
                                                                {product.priceStatus === 'TBA'
                                                                    ? 'Price not announced'
                                                                    : product.currentPrice == null
                                                                      ? 'Price unavailable'
                                                                      : `৳${Number(
                                                                            product.currentPrice
                                                                        ).toLocaleString('en-BD')}`}{' '}
                                                                ·{' '}
                                                                {product.stockQuantity > 0
                                                                    ? `${product.stockQuantity} in stock`
                                                                    : 'Out of stock'}
                                                            </span>
                                                        </span>

                                                        <ExternalLink size={13} />
                                                    </Link>
                                                ))}
                                        </div>
                                    )}

                                    {/* Order details */}
                                    {item.order && (
                                        <div className="mt-2 rounded-lg bg-brand-surface p-2 text-[11px]">
                                            <p>
                                                <b>Order:</b>{' '}
                                                {item.order.orderNumber}
                                            </p>

                                            <p>
                                                <b>Status:</b>{' '}
                                                {item.order.status}
                                            </p>

                                            <p>
                                                <b>Total:</b> ৳
                                                {Number(
                                                    item.order.totalAmount || 0
                                                ).toLocaleString('en-BD')}
                                            </p>

                                            <p>
                                                <b>Payment:</b>{' '}
                                                {item.order.paymentStatus ||
                                                    'Not available'}
                                            </p>

                                            {item.order.shipmentStatus && (
                                                <p>
                                                    <b>Shipment:</b>{' '}
                                                    {item.order.shipmentStatus}
                                                </p>
                                            )}

                                            {item.order.carrierName && (
                                                <p>
                                                    <b>Carrier:</b>{' '}
                                                    {item.order.carrierName}
                                                </p>
                                            )}

                                            {item.order.trackingNumber && (
                                                <p>
                                                    <b>Tracking:</b>{' '}
                                                    {item.order.trackingNumber}
                                                </p>
                                            )}

                                            {item.order.estimatedDeliveryAt && (
                                                <p>
                                                    <b>Estimated delivery:</b>{' '}
                                                    {new Date(
                                                        item.order.estimatedDeliveryAt
                                                    ).toLocaleDateString()}
                                                </p>
                                            )}

                                            {item.order.trackingUrl && (
                                                <a
                                                    href={item.order.trackingUrl}
                                                    target="_blank"
                                                    rel="noreferrer"
                                                    className="mt-1 inline-block font-bold text-brand-orange"
                                                >
                                                    Track shipment
                                                </a>
                                            )}

                                            <Link
                                                to="/account/orders"
                                                onClick={() => setOpen(false)}
                                                className="mt-1 inline-block font-bold text-brand-orange"
                                            >
                                                Open My Orders
                                            </Link>
                                        </div>
                                    )}

                                    {/* Support ticket */}
                                    {item.ticketId && (
                                        <p className="mt-2 font-bold text-green-700">
                                            Support ticket #{item.ticketId}{' '}
                                            submitted.
                                        </p>
                                    )}
                                </div>
                            ))}

                            {/* Loading */}
                            {loading && (
                                <div className="mr-auto flex items-center gap-2 rounded-2xl border border-brand-border bg-white px-3 py-2 text-xs text-brand-muted">
                                    <LoaderCircle
                                        size={14}
                                        className="animate-spin"
                                    />
                                    Checking verified store information…
                                </div>
                            )}

                            {/* Error */}
                            {error && (
                                <p
                                    role="alert"
                                    className="rounded-lg bg-red-50 p-2 text-[11px] text-red-700"
                                >
                                    {error}
                                </p>
                            )}

                            <div ref={bottomRef} />
                        </div>

                        {/* Input area */}
                        <div className="border-t border-brand-border bg-white p-3">
                            {/* Order lookup */}
                            {showOrderLookup && (
                                <div className="mb-2 flex gap-2">
                                    <input
                                        id="shoppingchatbot-order-number"
                                        name="orderNumber"
                                        type="text"
                                        autoComplete="off"
                                        value={orderNumber}
                                        onChange={(e) =>
                                            setOrderNumber(e.target.value)
                                        }
                                        onKeyDown={(e) => {
                                            if (e.key === 'Enter') {
                                                e.preventDefault();
                                                lookupOrder();
                                            }
                                        }}
                                        placeholder="Enter your order number"
                                        aria-label="Enter your order number"
                                        className="min-w-0 flex-1 rounded-lg border border-brand-border px-3 py-2 text-xs outline-none focus:border-brand-orange"
                                    />

                                    <button
                                        type="button"
                                        onClick={lookupOrder}
                                        disabled={
                                            !isCustomer ||
                                            !orderNumber.trim() ||
                                            loading
                                        }
                                        className="rounded-lg bg-brand-orange px-3 text-xs font-bold text-white disabled:opacity-50"
                                    >
                                        Track
                                    </button>
                                </div>
                            )}

                            {/* Quick actions */}
                            <div className="mb-2 flex flex-wrap gap-2">
                                <button
                                    type="button"
                                    onClick={() =>
                                        setShowOrderLookup((value) => !value)
                                    }
                                    className="rounded-full border border-brand-border px-2.5 py-1 text-[10px] font-semibold text-brand-muted hover:border-brand-orange hover:text-brand-orange"
                                >
                                    Track my order
                                </button>

                                <button
                                    type="button"
                                    disabled={!isCustomer || loading}
                                    onClick={() => {
                                        sendMessage(
                                            'Please connect me with customer support. ' +
                                                (message.trim() ||
                                                    'I need help with my shopping experience.'),
                                            {
                                                handoff: true,
                                            }
                                        );
                                    }}
                                    className="inline-flex items-center gap-1 rounded-full border border-brand-border px-2.5 py-1 text-[10px] font-semibold text-brand-muted hover:border-brand-orange hover:text-brand-orange disabled:opacity-40"
                                >
                                    <Headset size={11} />
                                    Customer support
                                </button>
                            </div>

                            {!isCustomer && showOrderLookup && (
                                <p className="mb-2 text-[10px] text-red-600">
                                    Sign in as a customer to access private
                                    order information.
                                </p>
                            )}

                            {/* Message form */}
                            <form
                                onSubmit={(e) => {
                                    e.preventDefault();
                                    sendMessage();
                                }}
                                className="flex items-center gap-2"
                            >
                                <input
                                    ref={messageInputRef}
                                    id="shoppingchatbot-message"
                                    name="message"
                                    type="text"
                                    autoComplete="off"
                                    value={message}
                                    onChange={(e) =>
                                        setMessage(e.target.value)
                                    }
                                    placeholder="Ask about products, prices, delivery…"
                                    maxLength={2000}
                                    aria-label="Ask about products, prices and delivery"
                                    className="min-w-0 flex-1 rounded-xl border border-brand-border px-3 py-2.5 text-xs outline-none focus:border-brand-orange"
                                />

                                <button
                                    type="submit"
                                    disabled={!message.trim() || loading}
                                    aria-label="Send message"
                                    className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-brand-orange text-white transition hover:bg-brand-orange-dark disabled:opacity-50"
                                >
                                    <Send size={16} />
                                </button>
                            </form>

                            <p className="mt-2 text-center text-[9px] text-brand-muted">
                                Product facts and order details are checked
                                against store records.
                            </p>
                        </div>
                    </section>
                )}

                {/* Floating chatbot button */}
                <button
                    type="button"
                    onClick={() => setOpen((value) => !value)}
                    aria-label={
                        open
                            ? 'Close shopping assistant'
                            : 'Open shopping assistant'
                    }
                    aria-expanded={open}
                    className="ml-auto flex h-14 w-14 items-center justify-center rounded-full bg-brand-orange text-white shadow-xl transition hover:scale-105 hover:bg-brand-orange-dark"
                >
                    {open ? <X size={23} /> : <MessageCircle size={24} />}
                </button>
            </div>
        </>
    );
}

export default ShoppingChatbot;
