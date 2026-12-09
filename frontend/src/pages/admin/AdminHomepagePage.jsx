import { useFeedback } from '../../components/feedback/FeedbackProvider';
import CustomSelect from '../../components/ui/CustomSelect';

import { useEffect, useState } from 'react';
import {
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query';
import {
  ImagePlus,
  Megaphone,
  Smartphone,
  Zap,
  Trash2,
  Plus,
  Save,
} from 'lucide-react';
import axiosClient from '../../api/axiosClient';
import {
  deleteAnnouncement,
  deleteBanner,
  deleteFlashSale,
  getAdminAnnouncements,
  getAdminBanners,
  getAdminFlashSales,
  saveAnnouncement,
  saveAppSettings,
  saveBanner,
  saveFlashSale,
  uploadHomepageAsset,
} from '../../api/homepageApi';

// ========================================
// Helpers
// ========================================

const safeValue = (value) => value ?? '';

const safeDateTime = (value) => {
  if (!value) return '';

  return String(value).slice(0, 16);
};

const inputClass =
  'w-full rounded-lg border border-[#DDE2EA] bg-white px-3 py-2.5 text-sm text-[#182238] outline-none focus:border-[#E87525]';

const labelClass =
  'mb-1.5 block text-xs font-semibold text-[#596579]';

// ========================================
// Initial States
// ========================================

const blankBanner = {
  title: '',
  desktopImageUrl: '',
  mobileImageUrl: '',
  targetUrl: '',
  displayOrder: 0,
  enabled: true,
  startsAt: '',
  endsAt: '',
};

const blankAnnouncement = {
  message: '',
  targetUrl: '',
  enabled: true,
  startsAt: '',
  endsAt: '',
};

const blankApp = {
  enabled: false,
  qrImageUrl: '',
  playStoreUrl: '',
  appStoreUrl: '',
  webAppUrl: '',
};

const blankSale = {
  name: '',
  description: '',
  startsAt: '',
  endsAt: '',
  status: 'DRAFT',
  displayOrder: 0,
  items: [],
};

// ========================================
// Reusable Components
// ========================================

function Field({ label, children }) {
  return (
    <label className="block">
      <span className={labelClass}>{label}</span>
      {children}
    </label>
  );
}

function SectionCard({ title, description, children }) {
  return (
    <section className="rounded-2xl border border-[#E1E5EC] bg-white p-5 shadow-sm sm:p-6">
      <div className="mb-5">
        <h2 className="text-base font-bold text-[#182238]">
          {title}
        </h2>

        {description && (
          <p className="mt-1 text-xs text-[#778195]">
            {description}
          </p>
        )}
      </div>

      {children}
    </section>
  );
}

// ========================================
// Main Component
// ========================================

function AdminHomepagePage() {
  const { confirm } = useFeedback();
  const client = useQueryClient();

  const [tab, setTab] = useState('banners');

  const [banner, setBanner] = useState({ ...blankBanner });

  const [announcement, setAnnouncement] = useState({
    ...blankAnnouncement,
  });

  const [app, setApp] = useState({ ...blankApp });

  const [sale, setSale] = useState({ ...blankSale });

  const [productId, setProductId] = useState('');
  const [salePrice, setSalePrice] = useState('');
  const [quantityLimit, setQuantityLimit] = useState('');

  const [notice, setNotice] = useState('');

  // ========================================
  // Homepage Settings Query
  // ========================================

  const homepageQuery = useQuery({
    queryKey: ['admin-homepage-settings'],
    queryFn: async () =>
      (await axiosClient.get('/homepage')).data,
  });

  useEffect(() => {
    const data = homepageQuery.data?.appDownload;

    if (!data) return;

    setApp({
      enabled: data.enabled ?? false,
      qrImageUrl: safeValue(data.qrImageUrl),
      playStoreUrl: safeValue(data.playStoreUrl),
      appStoreUrl: safeValue(data.appStoreUrl),
      webAppUrl: safeValue(data.webAppUrl),
    });
  }, [homepageQuery.data]);

  // ========================================
  // Other Queries
  // ========================================

  const bannersQuery = useQuery({
    queryKey: ['admin-home-banners'],
    queryFn: getAdminBanners,
  });

  const announcementsQuery = useQuery({
    queryKey: ['admin-home-announcements'],
    queryFn: getAdminAnnouncements,
  });

  const salesQuery = useQuery({
    queryKey: ['admin-home-sales'],
    queryFn: getAdminFlashSales,
  });

  const productsQuery = useQuery({
    queryKey: ['admin-home-products'],
    queryFn: async () =>
      (
        await axiosClient.get('/products/search', {
          params: {
            page: 0,
            size: 100,
            sortBy: 'newest',
            sortDirection: 'desc',
          },
        })
      ).data?.content ?? [],
  });

  const products = productsQuery.data ?? [];

  const selectedProduct = products.find(
    (item) => String(item.id) === String(productId),
  );

  // ========================================
  // Query Invalidation
  // ========================================

  const invalidate = () => {
    client.invalidateQueries({
      queryKey: ['admin-home-banners'],
    });

    client.invalidateQueries({
      queryKey: ['admin-home-announcements'],
    });

    client.invalidateQueries({
      queryKey: ['admin-home-sales'],
    });

    client.invalidateQueries({
      queryKey: ['homepage-content'],
    });

    client.invalidateQueries({
      queryKey: ['admin-homepage-settings'],
    });
  };

  // ========================================
  // Banner Mutation
  // ========================================

  const bannerMutation = useMutation({
    mutationFn: saveBanner,

    onSuccess: () => {
      setBanner({ ...blankBanner });
      setNotice('Banner saved.');
      invalidate();
    },

    onError: (e) =>
      setNotice(
        e.response?.data?.message ||
          'Could not save banner.',
      ),
  });

  // ========================================
  // Announcement Mutation
  // ========================================

  const announcementMutation = useMutation({
    mutationFn: saveAnnouncement,

    onSuccess: () => {
      setAnnouncement({ ...blankAnnouncement });
      setNotice('Announcement saved.');
      invalidate();
    },

    onError: (e) =>
      setNotice(
        e.response?.data?.message ||
          'Could not save announcement.',
      ),
  });

  // ========================================
  // App Settings Mutation
  // ========================================

  const appMutation = useMutation({
    mutationFn: saveAppSettings,

    onSuccess: () => {
      setNotice('App download settings saved.');
      invalidate();
    },

    onError: (e) =>
      setNotice(
        e.response?.data?.message ||
          'Could not save app settings.',
      ),
  });

  // ========================================
  // Flash Sale Mutation
  // ========================================

  const saleMutation = useMutation({
    mutationFn: saveFlashSale,

    onSuccess: () => {
      setSale({ ...blankSale });
      setNotice('Flash sale saved.');
      invalidate();
    },

    onError: (e) =>
      setNotice(
        e.response?.data?.message ||
          'Could not save flash sale.',
      ),
  });

  // ========================================
  // Image Upload Mutation
  // ========================================

  const uploadMutation = useMutation({
    mutationFn: uploadHomepageAsset,

    onError: (e) =>
      setNotice(
        e.response?.data?.message ||
          'Image upload failed.',
      ),
  });

  const uploadTo = async (file, key, setter) => {
    if (!file) return;

    try {
      const result = await uploadMutation.mutateAsync(file);

      setter((current) => ({
        ...current,
        [key]: safeValue(result?.url),
      }));

      setNotice('Image uploaded.');
    } catch {
      // Mutation handles the error.
    }
  };

  // ========================================
  // Edit Handlers
  // ========================================

  const editBanner = (item) => {
    setBanner({
      id: item.id,
      title: safeValue(item.title),
      desktopImageUrl: safeValue(item.desktopImageUrl),
      mobileImageUrl: safeValue(item.mobileImageUrl),
      targetUrl: safeValue(item.targetUrl),
      displayOrder: item.displayOrder ?? 0,
      enabled: item.enabled ?? true,
      startsAt: safeDateTime(item.startsAt),
      endsAt: safeDateTime(item.endsAt),
    });

    setNotice('');
    setTab('banners');
  };

  const editAnnouncement = (item) => {
    setAnnouncement({
      id: item.id,
      message: safeValue(item.message),
      targetUrl: safeValue(item.targetUrl),
      enabled: item.enabled ?? true,
      startsAt: safeDateTime(item.startsAt),
      endsAt: safeDateTime(item.endsAt),
    });

    setNotice('');
    setTab('announcement');
  };

  const editSale = (item) => {
    setSale({
      id: item.id,
      name: safeValue(item.name),
      description: safeValue(item.description),
      startsAt: safeDateTime(item.startsAt),
      endsAt: safeDateTime(item.endsAt),
      status: safeValue(item.status) || 'DRAFT',
      displayOrder: item.displayOrder ?? 0,

      items: (item.items ?? []).map((i) => ({
        productId: i.productId,
        salePrice: i.salePrice ?? 0,
        quantityLimit: i.quantityLimit ?? 0,
      })),
    });

    setNotice('');
    setTab('sales');
  };

  // ========================================
  // Add Flash Sale Product
  // ========================================

  const addSaleProduct = () => {
    if (
      !selectedProduct ||
      !salePrice ||
      !quantityLimit
    ) {
      return;
    }

    if (
      sale.items.some(
        (item) =>
          Number(item.productId) ===
          Number(selectedProduct.id),
      )
    ) {
      setNotice(
        'This product is already in the campaign.',
      );
      return;
    }

    setSale((current) => ({
      ...current,

      items: [
        ...current.items,
        {
          productId: Number(selectedProduct.id),
          salePrice: Number(salePrice),
          quantityLimit: Number(quantityLimit),
        },
      ],
    }));

    setProductId('');
    setSalePrice('');
    setQuantityLimit('');
    setNotice('');
  };

  // ========================================
  // Tabs
  // ========================================

  const tabs = [
    ['banners', 'Hero Banners', ImagePlus],
    ['announcement', 'Announcement', Megaphone],
    ['app', 'App Download', Smartphone],
    ['sales', 'Flash Sales', Zap],
  ];

  // ========================================
  // Render
  // ========================================

  return (
    <div className="space-y-6 p-4 sm:p-6 lg:p-8">

      {/* Page Header */}

      <div>
        <p className="text-xs font-bold uppercase tracking-[0.16em] text-[#E87525]">
          Storefront
        </p>

        <h1 className="mt-1 text-2xl font-extrabold text-[#182238]">
          Homepage Management
        </h1>

        <p className="mt-2 text-sm text-[#778195]">
          Manage published homepage content, campaign
          schedules and app download links.
        </p>
      </div>

      {/* Tabs */}

      <div className="flex flex-wrap gap-2">
        {tabs.map(([key, name, Icon]) => (
          <button
            key={key}
            type="button"
            onClick={() => {
              setTab(key);
              setNotice('');
            }}
            className={`inline-flex items-center gap-2 rounded-lg px-4 py-2.5 text-xs font-bold transition ${
              tab === key
                ? 'bg-[#E87525] text-white'
                : 'border border-[#DDE2EA] bg-white text-[#596579] hover:border-[#E87525]'
            }`}
          >
            <Icon size={15} />
            {name}
          </button>
        ))}
      </div>

      {/* Notice */}

      {notice && (
        <p
          role="status"
          className="rounded-lg bg-orange-50 px-4 py-3 text-sm text-orange-800"
        >
          {notice}
        </p>
      )}

      {/* ================================== */}
      {/* BANNERS */}
      {/* ================================== */}

      {tab === 'banners' && (
        <div className="grid gap-5 xl:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">

          <SectionCard
            title={
              banner.id
                ? 'Edit hero banner'
                : 'Create hero banner'
            }
            description="Upload artwork with its text and call-to-action already embedded in the image. Desktop and mobile artwork can differ."
          >
            <form
              className="space-y-4"
              onSubmit={(e) => {
                e.preventDefault();

                bannerMutation.mutate({
                  ...banner,
                  displayOrder: Number(banner.displayOrder),
                  startsAt: banner.startsAt || null,
                  endsAt: banner.endsAt || null,
                });
              }}
            >

              <Field label="Banner title">
                <input id="adminhomepagepage-title-1" name="adminhomepagepage_title_1"
                  className={inputClass}
                  value={banner.title ?? ''}
                  onChange={(e) =>
                    setBanner((current) => ({
                      ...current,
                      title: e.target.value,
                    }))
                  }
                  required
                  maxLength={160}
                />
              </Field>

              <Field label="Desktop image">
                <input id="adminhomepagepage-file-2" name="adminhomepagepage_file_2"
                  className={inputClass}
                  type="file"
                  accept="image/png,image/jpeg,image/webp,image/avif"
                  onChange={(e) =>
                    uploadTo(
                      e.target.files?.[0],
                      'desktopImageUrl',
                      setBanner,
                    )
                  }
                />

                {banner.desktopImageUrl && (
                  <img width={1200} height={675}
                    src={banner.desktopImageUrl}
                    alt="Desktop banner preview"
                    className="mt-2 max-h-36 w-full rounded-lg object-cover"
                  />
                )}
              </Field>

              <Field label="Mobile image (optional)">
                <input id="adminhomepagepage-file-3" name="adminhomepagepage_file_3"
                  className={inputClass}
                  type="file"
                  accept="image/png,image/jpeg,image/webp,image/avif"
                  onChange={(e) =>
                    uploadTo(
                      e.target.files?.[0],
                      'mobileImageUrl',
                      setBanner,
                    )
                  }
                />

                {banner.mobileImageUrl && (
                  <img width={360} height={640}
                    src={banner.mobileImageUrl}
                    alt="Mobile banner preview"
                    className="mt-2 max-h-36 rounded-lg object-contain"
                  />
                )}
              </Field>

              <Field label="Click destination URL">
                <input id="adminhomepagepage-products_or_https-4" name="adminhomepagepage_products_or_https_4"
                  className={inputClass}
                  value={banner.targetUrl ?? ''}
                  onChange={(e) =>
                    setBanner((current) => ({
                      ...current,
                      targetUrl: e.target.value,
                    }))
                  }
                  placeholder="/products or https://..."
                />
              </Field>

              <div className="grid gap-3 sm:grid-cols-3">

                <Field label="Display order">
                  <input id="adminhomepagepage-displayorder-5" name="adminhomepagepage_displayorder_5"
                    className={inputClass}
                    type="number"
                    value={banner.displayOrder ?? 0}
                    onChange={(e) =>
                      setBanner((current) => ({
                        ...current,
                        displayOrder: e.target.value,
                      }))
                    }
                  />
                </Field>

                <Field label="Starts at">
                  <input id="adminhomepagepage-startsat-6" name="adminhomepagepage_startsat_6"
                    className={inputClass}
                    type="datetime-local"
                    value={banner.startsAt ?? ''}
                    onChange={(e) =>
                      setBanner((current) => ({
                        ...current,
                        startsAt: e.target.value,
                      }))
                    }
                  />
                </Field>

                <Field label="Ends at">
                  <input id="adminhomepagepage-endsat-7" name="adminhomepagepage_endsat_7"
                    className={inputClass}
                    type="datetime-local"
                    value={banner.endsAt ?? ''}
                    onChange={(e) =>
                      setBanner((current) => ({
                        ...current,
                        endsAt: e.target.value,
                      }))
                    }
                  />
                </Field>

              </div>

              <label className="flex items-center gap-2 text-xs font-semibold text-[#596579]">
                <input id="adminhomepagepage-enabled-8" name="adminhomepagepage_enabled_8"
                  type="checkbox"
                  checked={banner.enabled ?? true}
                  onChange={(e) =>
                    setBanner((current) => ({
                      ...current,
                      enabled: e.target.checked,
                    }))
                  }
                />
                Enabled
              </label>

              <div className="flex gap-2">

                <button
                  disabled={
                    bannerMutation.isPending ||
                    uploadMutation.isPending ||
                    !banner.desktopImageUrl
                  }
                  className="inline-flex items-center gap-2 rounded-lg bg-[#E87525] px-4 py-2.5 text-xs font-bold text-white disabled:opacity-50"
                >
                  <Save size={15} />
                  Save banner
                </button>

                <button
                  type="button"
                  onClick={() => setBanner({ ...blankBanner })}
                  className="rounded-lg border border-[#DDE2EA] px-4 py-2.5 text-xs font-semibold"
                >
                  Reset
                </button>

              </div>
            </form>
          </SectionCard>

          <SectionCard title="Existing banners">
            <div className="space-y-3">

              {(bannersQuery.data ?? []).map((item) => (
                <div
                  key={item.id}
                  className="flex gap-3 rounded-xl border border-[#E1E5EC] p-3"
                >
                  {item.desktopImageUrl && (
                    <img width={112} height={80}
                      src={item.desktopImageUrl}
                      alt={safeValue(item.title)}
                      className="h-20 w-28 rounded-lg object-cover"
                    />
                  )}

                  <div className="min-w-0 flex-1">

                    <p className="truncate text-sm font-bold">
                      {safeValue(item.title)}
                    </p>

                    <p className="mt-1 text-xs text-[#778195]">
                      Order {item.displayOrder ?? 0} ·{' '}
                      {item.enabled ? 'Enabled' : 'Disabled'}
                    </p>

                    <div className="mt-2 flex gap-3 text-xs">

                      <button
                        type="button"
                        onClick={() => editBanner(item)}
                        className="font-semibold text-[#E87525]"
                      >
                        Edit
                      </button>

                      <button
                        type="button"
                        onClick={async () => {
                          if (await confirm({
                            title: 'Delete this banner?',
                            message: 'This action cannot be undone.',
                            confirmLabel: 'Delete banner',
                            destructive: true,
                          })) {
                            try {
                              await deleteBanner(item.id);
                              invalidate();
                              setNotice('Banner deleted.');
                            } catch (e) {
                              setNotice(
                                e.response?.data?.message ||
                                  'Banner could not be deleted.',
                              );
                            }
                          }
                        }}
                        className="font-semibold text-red-600"
                      >
                        Delete
                      </button>

                    </div>
                  </div>
                </div>
              ))}

              {(bannersQuery.data ?? []).length === 0 && (
                <p className="text-sm text-[#778195]">
                  No banners created yet.
                </p>
              )}

            </div>
          </SectionCard>

        </div>
      )}

      {/* ================================== */}
      {/* ANNOUNCEMENT */}
      {/* ================================== */}

      {tab === 'announcement' && (
        <div className="grid gap-5 xl:grid-cols-2">

          <SectionCard
            title="Announcement bar"
            description="No emoji is added automatically; enter the exact text you want customers to see."
          >
            <form
              className="space-y-4"
              onSubmit={(e) => {
                e.preventDefault();

                announcementMutation.mutate({
                  ...announcement,
                  startsAt: announcement.startsAt || null,
                  endsAt: announcement.endsAt || null,
                });
              }}
            >

              <Field label="Announcement text">
                <input id="adminhomepagepage-message-9" name="adminhomepagepage_message_9"
                  className={inputClass}
                  value={announcement.message ?? ''}
                  onChange={(e) =>
                    setAnnouncement((current) => ({
                      ...current,
                      message: e.target.value,
                    }))
                  }
                  maxLength={300}
                  required
                />
              </Field>

              <Field label="Destination URL">
                <input id="adminhomepagepage-products-10" name="adminhomepagepage_products_10"
                  className={inputClass}
                  value={announcement.targetUrl ?? ''}
                  onChange={(e) =>
                    setAnnouncement((current) => ({
                      ...current,
                      targetUrl: e.target.value,
                    }))
                  }
                  placeholder="/products"
                />
              </Field>

              <div className="grid gap-3 sm:grid-cols-2">

                <Field label="Starts at">
                  <input id="adminhomepagepage-startsat-11" name="adminhomepagepage_startsat_11"
                    className={inputClass}
                    type="datetime-local"
                    value={announcement.startsAt ?? ''}
                    onChange={(e) =>
                      setAnnouncement((current) => ({
                        ...current,
                        startsAt: e.target.value,
                      }))
                    }
                  />
                </Field>

                <Field label="Ends at">
                  <input id="adminhomepagepage-endsat-12" name="adminhomepagepage_endsat_12"
                    className={inputClass}
                    type="datetime-local"
                    value={announcement.endsAt ?? ''}
                    onChange={(e) =>
                      setAnnouncement((current) => ({
                        ...current,
                        endsAt: e.target.value,
                      }))
                    }
                  />
                </Field>

              </div>

              <label className="flex items-center gap-2 text-xs font-semibold">
                <input id="adminhomepagepage-enabled-13" name="adminhomepagepage_enabled_13"
                  type="checkbox"
                  checked={announcement.enabled ?? true}
                  onChange={(e) =>
                    setAnnouncement((current) => ({
                      ...current,
                      enabled: e.target.checked,
                    }))
                  }
                />
                Enabled
              </label>

              <div className="flex gap-2">

                <button
                  disabled={announcementMutation.isPending}
                  className="rounded-lg bg-[#E87525] px-4 py-2.5 text-xs font-bold text-white disabled:opacity-50"
                >
                  Save announcement
                </button>

                <button
                  type="button"
                  onClick={() =>
                    setAnnouncement({ ...blankAnnouncement })
                  }
                  className="rounded-lg border border-[#DDE2EA] px-4 py-2.5 text-xs font-semibold"
                >
                  Reset
                </button>

              </div>
            </form>
          </SectionCard>

          <SectionCard title="Saved announcements">
            <div className="space-y-3">

              {(announcementsQuery.data ?? []).map((item) => (
                <div
                  key={item.id}
                  className="rounded-xl border border-[#E1E5EC] p-3"
                >

                  <p className="text-sm font-semibold">
                    {safeValue(item.message)}
                  </p>

                  <p className="mt-1 text-xs text-[#778195]">
                    {item.enabled ? 'Enabled' : 'Disabled'}
                  </p>

                  <div className="mt-2 flex gap-3 text-xs">

                    <button
                      type="button"
                      onClick={() => editAnnouncement(item)}
                      className="font-semibold text-[#E87525]"
                    >
                      Edit
                    </button>

                    <button
                      type="button"
                      onClick={async () => {
                        if (await confirm({ title: 'Delete this announcement?', message: 'This action cannot be undone.', confirmLabel: 'Delete announcement', destructive: true })) {
                          try {
                            await deleteAnnouncement(item.id);
                            invalidate();
                            setNotice('Announcement deleted.');
                          } catch (e) {
                            setNotice(
                              e.response?.data?.message ||
                                'Announcement could not be deleted.',
                            );
                          }
                        }
                      }}
                      className="font-semibold text-red-600"
                    >
                      Delete
                    </button>

                  </div>
                </div>
              ))}

              {(announcementsQuery.data ?? []).length === 0 && (
                <p className="text-sm text-[#778195]">
                  No announcements created yet.
                </p>
              )}

            </div>
          </SectionCard>

        </div>
      )}

      {/* ================================== */}
      {/* APP DOWNLOAD */}
      {/* ================================== */}

      {tab === 'app' && (
        <SectionCard
          title="Download Our App"
          description="This section stays hidden on the storefront until Enabled is turned on. Store links are optional; use the web app link if native apps are not released."
        >
          <form
            className="grid gap-4 md:grid-cols-2"
            onSubmit={(e) => {
              e.preventDefault();

              appMutation.mutate({
                enabled: app.enabled ?? false,
                qrImageUrl: safeValue(app.qrImageUrl),
                playStoreUrl: safeValue(app.playStoreUrl),
                appStoreUrl: safeValue(app.appStoreUrl),
                webAppUrl: safeValue(app.webAppUrl),
              });
            }}
          >

            <Field label="QR code image URL">
              <input id="adminhomepagepage-qrimageurl-14" name="adminhomepagepage_qrimageurl_14"
                className={inputClass}
                value={app.qrImageUrl ?? ''}
                onChange={(e) =>
                  setApp((current) => ({
                    ...current,
                    qrImageUrl: e.target.value,
                  }))
                }
              />
            </Field>

            <Field label="QR image upload">
              <input id="adminhomepagepage-file-15" name="adminhomepagepage_file_15"
                className={inputClass}
                type="file"
                accept="image/png,image/jpeg,image/webp"
                onChange={(e) =>
                  uploadTo(
                    e.target.files?.[0],
                    'qrImageUrl',
                    setApp,
                  )
                }
              />

              {app.qrImageUrl && (
                <img width={144} height={144}
                  src={app.qrImageUrl}
                  alt="QR code preview"
                  className="mt-2 max-h-36 rounded-lg object-contain"
                />
              )}
            </Field>

            <Field label="Google Play URL">
              <input id="adminhomepagepage-playstoreurl-16" name="adminhomepagepage_playstoreurl_16"
                className={inputClass}
                type="url"
                value={app.playStoreUrl ?? ''}
                onChange={(e) =>
                  setApp((current) => ({
                    ...current,
                    playStoreUrl: e.target.value,
                  }))
                }
              />
            </Field>

            <Field label="Apple App Store URL">
              <input id="adminhomepagepage-appstoreurl-17" name="adminhomepagepage_appstoreurl_17"
                className={inputClass}
                type="url"
                value={app.appStoreUrl ?? ''}
                onChange={(e) =>
                  setApp((current) => ({
                    ...current,
                    appStoreUrl: e.target.value,
                  }))
                }
              />
            </Field>

            <Field label="Web app / PWA URL">
              <input id="adminhomepagepage-webappurl-18" name="adminhomepagepage_webappurl_18"
                className={inputClass}
                type="url"
                value={app.webAppUrl ?? ''}
                onChange={(e) =>
                  setApp((current) => ({
                    ...current,
                    webAppUrl: e.target.value,
                  }))
                }
              />
            </Field>

            <label className="flex items-center gap-2 text-xs font-semibold">
              <input id="adminhomepagepage-enabled-19" name="adminhomepagepage_enabled_19"
                type="checkbox"
                checked={app.enabled ?? false}
                onChange={(e) =>
                  setApp((current) => ({
                    ...current,
                    enabled: e.target.checked,
                  }))
                }
              />
              Show app download section on homepage
            </label>

            <div className="md:col-span-2">

              <button
                disabled={appMutation.isPending}
                className="rounded-lg bg-[#E87525] px-4 py-2.5 text-xs font-bold text-white disabled:opacity-50"
              >
                Save app settings
              </button>

            </div>
          </form>
        </SectionCard>
      )}

      {/* ================================== */}
      {/* FLASH SALES */}
      {/* ================================== */}

      {tab === 'sales' && (
        <div className="grid gap-5 xl:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">

          <SectionCard
            title={
              sale.id
                ? 'Edit flash sale campaign'
                : 'Create flash sale campaign'
            }
            description="The checkout validates campaign quantity limits and reserves sale quantities with the order."
          >
            <form
              className="space-y-4"
              onSubmit={(e) => {
                e.preventDefault();

                saleMutation.mutate({
                  ...sale,
                  displayOrder: Number(sale.displayOrder),
                  startsAt: sale.startsAt,
                  endsAt: sale.endsAt,

                  items: sale.items.map((i) => ({
                    ...i,
                    salePrice: Number(i.salePrice),
                    quantityLimit: Number(i.quantityLimit),
                  })),
                });
              }}
            >

              <Field label="Campaign name">
                <input id="adminhomepagepage-name-20" name="adminhomepagepage_name_20"
                  className={inputClass}
                  value={sale.name ?? ''}
                  onChange={(e) =>
                    setSale((current) => ({
                      ...current,
                      name: e.target.value,
                    }))
                  }
                  required
                />
              </Field>

              <Field label="Description">
                <textarea id="adminhomepagepage-description-21" name="adminhomepagepage_description_21"
                  className={inputClass}
                  rows="2"
                  value={sale.description ?? ''}
                  onChange={(e) =>
                    setSale((current) => ({
                      ...current,
                      description: e.target.value,
                    }))
                  }
                />
              </Field>

              <div className="grid gap-3 sm:grid-cols-2">

                <Field label="Starts at">
                  <input id="adminhomepagepage-startsat-22" name="adminhomepagepage_startsat_22"
                    className={inputClass}
                    type="datetime-local"
                    value={sale.startsAt ?? ''}
                    onChange={(e) =>
                      setSale((current) => ({
                        ...current,
                        startsAt: e.target.value,
                      }))
                    }
                    required
                  />
                </Field>

                <Field label="Ends at">
                  <input id="adminhomepagepage-endsat-23" name="adminhomepagepage_endsat_23"
                    className={inputClass}
                    type="datetime-local"
                    value={sale.endsAt ?? ''}
                    onChange={(e) =>
                      setSale((current) => ({
                        ...current,
                        endsAt: e.target.value,
                      }))
                    }
                    required
                  />
                </Field>

              </div>

              <div className="grid gap-3 sm:grid-cols-2">

                <Field label="Status">
                  <CustomSelect id="adminhomepagepage-status-24" name="adminhomepagepage_status_24"
                    className={inputClass}
                    value={sale.status ?? 'DRAFT'}
                    onChange={(e) =>
                      setSale((current) => ({
                        ...current,
                        status: e.target.value,
                      }))
                    }
                  >
                    <option value="DRAFT">Draft</option>
                    <option value="ACTIVE">Active</option>
                    <option value="PAUSED">Paused</option>
                    <option value="ENDED">Ended</option>
                  </CustomSelect>
                </Field>

                <Field label="Display order">
                  <input id="adminhomepagepage-displayorder-25" name="adminhomepagepage_displayorder_25"
                    className={inputClass}
                    type="number"
                    value={sale.displayOrder ?? 0}
                    onChange={(e) =>
                      setSale((current) => ({
                        ...current,
                        displayOrder: e.target.value,
                      }))
                    }
                  />
                </Field>

              </div>

              {/* Add Products */}

              <div className="rounded-xl bg-[#F5F6FA] p-3">

                <p className="mb-3 text-xs font-bold">
                  Add products
                </p>

                <div className="grid gap-2 sm:grid-cols-3">

                  <CustomSelect id="adminhomepagepage-productid-26" name="adminhomepagepage_productid_26"
                    className={inputClass}
                    value={productId ?? ''}
                    onChange={(e) => {
                      const selectedId = e.target.value;

                      setProductId(selectedId);

                      const p = products.find(
                        (x) => String(x.id) === selectedId,
                      );

                      if (p?.price != null) {
                        setSalePrice(
                          String(
                            Math.max(
                              0,
                              Number(
                                p.effectivePrice ?? p.price,
                              ) - 1,
                            ),
                          ),
                        );
                      } else {
                        setSalePrice('');
                      }
                    }}
                  >
                    <option value="">Select product</option>

                    {products.map((p) => (
                      <option key={p.id} value={p.id}>
                        {safeValue(p.name)}
                      </option>
                    ))}
                  </CustomSelect>

                  <input id="adminhomepagepage-sale_price-27" name="adminhomepagepage_sale_price_27"
                    className={inputClass}
                    type="number"
                    min="0.01"
                    step="0.01"
                    placeholder="Sale price"
                    value={salePrice ?? ''}
                    onChange={(e) =>
                      setSalePrice(e.target.value)
                    }
                  />

                  <input id="adminhomepagepage-quantity_limit-28" name="adminhomepagepage_quantity_limit_28"
                    className={inputClass}
                    type="number"
                    min="1"
                    step="1"
                    placeholder="Quantity limit"
                    value={quantityLimit ?? ''}
                    onChange={(e) =>
                      setQuantityLimit(e.target.value)
                    }
                  />

                </div>

                <button
                  type="button"
                  onClick={addSaleProduct}
                  className="mt-2 inline-flex items-center gap-1 text-xs font-bold text-[#E87525]"
                >
                  <Plus size={14} />
                  Add product
                </button>

              </div>

              {/* Campaign Products */}

              <div className="space-y-2">

                {sale.items.map((item, index) => (
                  <div
                    key={item.productId}
                    className="flex items-center justify-between rounded-lg border border-[#E1E5EC] p-2 text-xs"
                  >

                    <span>
                      {safeValue(
                        products.find(
                          (p) =>
                            Number(p.id) ===
                            Number(item.productId),
                        )?.name,
                      ) || `Product #${item.productId}`}

                      {' · '}
                      ৳{item.salePrice}
                      {' · '}
                      limit {item.quantityLimit}
                    </span>

                    <button
                      type="button"
                      onClick={() =>
                        setSale((current) => ({
                          ...current,

                          items: current.items.filter(
                            (_, i) => i !== index,
                          ),
                        }))
                      }
                      className="text-red-600"
                    >
                      <Trash2 size={15} />
                    </button>

                  </div>
                ))}

                {sale.items.length === 0 && (
                  <p className="text-xs text-[#778195]">
                    No products added to this campaign.
                  </p>
                )}

              </div>

              <div className="flex gap-2">

                <button
                  disabled={
                    saleMutation.isPending ||
                    sale.items.length === 0
                  }
                  className="rounded-lg bg-[#E87525] px-4 py-2.5 text-xs font-bold text-white disabled:opacity-50"
                >
                  Save campaign
                </button>

                <button
                  type="button"
                  onClick={() => {
                    setSale({ ...blankSale });
                    setProductId('');
                    setSalePrice('');
                    setQuantityLimit('');
                  }}
                  className="rounded-lg border border-[#DDE2EA] px-4 py-2.5 text-xs font-semibold"
                >
                  Reset
                </button>

              </div>

            </form>
          </SectionCard>

          {/* Existing Campaigns */}

          <SectionCard title="Existing campaigns">
            <div className="space-y-3">

              {(salesQuery.data ?? []).map((item) => (
                <div
                  key={item.id}
                  className="rounded-xl border border-[#E1E5EC] p-3"
                >

                  <div className="flex items-start justify-between gap-2">

                    <div>

                      <p className="text-sm font-bold">
                        {safeValue(item.name)}
                      </p>

                      <p className="mt-1 text-xs text-[#778195]">
                        {safeValue(item.status)} ·{' '}
                        {item.items?.length ?? 0} products
                      </p>

                      <p className="mt-1 text-xs text-[#778195]">
                        {item.startsAt
                          ? new Date(item.startsAt).toLocaleString()
                          : 'Not scheduled'}

                        {' — '}

                        {item.endsAt
                          ? new Date(item.endsAt).toLocaleString()
                          : 'Not scheduled'}
                      </p>

                    </div>

                    <span className="rounded bg-orange-50 px-2 py-1 text-[10px] font-bold text-orange-700">
                      #{item.id}
                    </span>

                  </div>

                  <div className="mt-3 flex gap-3 text-xs">

                    <button
                      type="button"
                      onClick={() => editSale(item)}
                      className="font-semibold text-[#E87525]"
                    >
                      Edit
                    </button>

                    <button
                      type="button"
                      onClick={async () => {
                        if (await confirm({ title: 'Delete this campaign?', message: 'This action cannot be undone.', confirmLabel: 'Delete campaign', destructive: true })) {
                          try {
                            await deleteFlashSale(item.id);

                            invalidate();

                            setNotice('Campaign deleted.');
                          } catch (e) {
                            setNotice(
                              e.response?.data?.message ||
                                'Campaign could not be deleted.',
                            );
                          }
                        }
                      }}
                      className="font-semibold text-red-600"
                    >
                      Delete
                    </button>

                  </div>

                </div>
              ))}

              {(salesQuery.data ?? []).length === 0 && (
                <p className="text-sm text-[#778195]">
                  No campaigns created yet.
                </p>
              )}

            </div>
          </SectionCard>

        </div>
      )}

    </div>
  );
}

export default AdminHomepagePage;
